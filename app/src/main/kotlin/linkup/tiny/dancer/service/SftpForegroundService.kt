package linkup.tiny.dancer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.Manifest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import linkup.tiny.dancer.MainActivity
import linkup.tiny.dancer.R
import linkup.tiny.dancer.data.NetworkInfoHelper
import linkup.tiny.dancer.data.ServerPrefs
import linkup.tiny.dancer.sftp.SftpEngineConfig
import linkup.tiny.dancer.sftp.SftpServerEngine
import linkup.tiny.dancer.sftp.SftpServerStatus
import linkup.tiny.dancer.sftp.SftpStateHub
import linkup.tiny.dancer.sftp.SshAuthorizedKeys
import java.io.File
import java.time.Duration
import java.time.Instant

class SftpForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()
    private val idleLock = Any()
    @Volatile
    private var engine: SftpServerEngine? = null
    private var idleStopJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    lifecycleMutex.withLock { stopEngineLocked() }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            ACTION_RESTART -> {
                startForegroundInternal(getString(R.string.notification_starting))
                serviceScope.launch {
                    lifecycleMutex.withLock {
                        stopEngineLocked()
                        startEngineLocked()
                    }
                }
            }
            else -> {
                startForegroundInternal(getString(R.string.notification_starting))
                serviceScope.launch {
                    lifecycleMutex.withLock { startEngineLocked() }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        cancelIdleStop()
        val current = engine
        engine = null
        releaseLocks()
        if (SftpStateHub.status.value !is SftpServerStatus.Error) {
            SftpStateHub.update(SftpServerStatus.Stopped)
        }
        SftpTileService.requestSync(this)
        serviceScope.cancel()
        if (current != null) {
            Thread({
                runCatching { current.stop() }
                    .onFailure { Log.w(TAG, "Failed to stop SFTP engine during destroy", it) }
            }, "sftp-engine-destroy-stop").apply {
                isDaemon = true
                start()
            }
        }
        super.onDestroy()
    }

    private fun startEngineLocked() {
        if (engine != null) return
        if (!Environment.isExternalStorageManager()) {
            failStart(getString(R.string.error_storage_permission_missing))
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
            ContextCompat.checkSelfPermission(
                this@SftpForegroundService,
                Manifest.permission.ACCESS_LOCAL_NETWORK,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            failStart(getString(R.string.error_local_network_permission_missing))
            return
        }

        val prefs = ServerPrefs(this@SftpForegroundService)
        val settings = prefs.snapshot()
        val parsedKeys = SshAuthorizedKeys.parse(settings.authorizedKeys)
        if (!settings.passwordAuthEnabled && parsedKeys.keys.isEmpty()) {
            failStart(getString(R.string.error_no_auth_method))
            return
        }

        val rootFile = File(settings.rootDir)
        if (!rootFile.isDirectory) {
            failStart(getString(R.string.error_root_missing, settings.rootDir))
            return
        }

        SftpStateHub.update(SftpServerStatus.Starting)
        SftpTileService.requestSync(this@SftpForegroundService)

        var startedEngine: SftpServerEngine? = null
        try {
            val hostKeyFile = File(noBackupFilesDir, "sftp_host_key").toPath()
            lateinit var newEngine: SftpServerEngine
            newEngine = SftpServerEngine(
                config = SftpEngineConfig(
                    bindHost = "0.0.0.0",
                    port = settings.port,
                    username = settings.username,
                    password = settings.password,
                    passwordAuthEnabled = settings.passwordAuthEnabled,
                    authorizedKeys = parsedKeys.keys,
                    rootDir = rootFile.toPath(),
                    hostKeyFile = hostKeyFile,
                    homeDir = filesDir.toPath(),
                    readOnly = settings.readOnly,
                ),
                onClientsChanged = clientsCallback@{ clients ->
                    if (engine !== newEngine) return@clientsCallback
                    if (clients.isEmpty()) {
                        val deadline = Instant.now().plusMillis(IDLE_TIMEOUT_MS)
                        SftpStateHub.updateClients(clients, idleStopAt = deadline)
                        scheduleIdleStop(newEngine, deadline)
                    } else {
                        SftpStateHub.updateClients(clients, idleStopAt = null)
                        cancelIdleStop()
                    }
                },
                onSessionError = { err ->
                    Log.w(TAG, "SFTP session error: ${err.message}", err)
                },
            )
            startedEngine = newEngine
            engine = newEngine
            newEngine.start()
            acquireLocks()

            val idleDeadline = Instant.now().plusMillis(IDLE_TIMEOUT_MS)
            val runningStatus = SftpServerStatus.Running(
                port = newEngine.boundPort,
                startedAt = Instant.now(),
                hostKeyFingerprint = newEngine.hostKeyFingerprint,
                idleStopAt = idleDeadline,
            )
            SftpStateHub.update(runningStatus)
            scheduleIdleStop(newEngine, idleDeadline)
            SftpTileService.requestSync(this@SftpForegroundService)

            val primaryIp = NetworkInfoHelper.getLocalIpv4Addresses().firstOrNull()?.ipv4
            val contentText = if (primaryIp != null) {
                "sftp://${settings.username}@$primaryIp:${newEngine.boundPort}"
            } else {
                getString(R.string.notification_running_port, newEngine.boundPort)
            }
            updateNotification(contentText)
            Log.i(TAG, "SFTP server started on port ${newEngine.boundPort}")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start SFTP server", t)
            if (startedEngine != null) {
                if (engine === startedEngine) {
                    engine = null
                }
                runCatching { startedEngine.stop() }
            }
            failStart(t.message ?: t.javaClass.simpleName)
        }
    }

    private fun stopEngineLocked() {
        cancelIdleStop()
        val current = engine
        engine = null
        current?.stop()
        releaseLocks()
        SftpStateHub.update(SftpServerStatus.Stopped)
        SftpTileService.requestSync(this@SftpForegroundService)
    }

    private fun scheduleIdleStop(targetEngine: SftpServerEngine, deadline: Instant) {
        synchronized(idleLock) {
            idleStopJob?.cancel()
            idleStopJob = serviceScope.launch {
                val waitMs = Duration.between(Instant.now(), deadline).toMillis().coerceAtLeast(0L)
                delay(waitMs)
                val shouldStop = lifecycleMutex.withLock {
                    val running = SftpStateHub.status.value as? SftpServerStatus.Running
                    if (engine === targetEngine && running != null && running.activeClients.isEmpty()) {
                        synchronized(idleLock) { idleStopJob = null }
                        stopEngineLocked()
                        true
                    } else {
                        false
                    }
                }
                if (shouldStop) {
                    Log.i(TAG, "No active clients for ${IDLE_TIMEOUT_MS / 60_000}m; auto-stopped SFTP server")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    private fun cancelIdleStop() {
        synchronized(idleLock) {
            idleStopJob?.cancel()
            idleStopJob = null
        }
    }

    private fun acquireLocks() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to acquire WakeLock", e)
        }

        try {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(WifiManager::class.java)
                wifiLock = wm?.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, WIFI_LOCK_TAG)?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to acquire WifiLock", e)
        }
    }

    private fun releaseLocks() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to release WakeLock", e)
        }
        wakeLock = null

        try {
            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to release WifiLock", e)
        }
        wifiLock = null
    }

    private fun failStart(reason: String) {
        cancelIdleStop()
        val current = engine
        engine = null
        runCatching { current?.stop() }
        releaseLocks()
        SftpStateHub.update(SftpServerStatus.Error(reason))
        SftpTileService.requestSync(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundInternal(contentText: String) {
        startForeground(
            NOTIFICATION_ID,
            buildNotification(contentText),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
    }

    private fun updateNotification(contentText: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SftpForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sftp)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "SftpForegroundService"
        private const val WAKE_LOCK_TAG = "SftpLinkUp::ServerLock"
        private const val WIFI_LOCK_TAG = "SftpLinkUp::WifiLock"
        private const val IDLE_TIMEOUT_MS = 5 * 60 * 1000L
        private const val CHANNEL_ID = "sftp_server_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "linkup.tiny.dancer.action.START"
        const val ACTION_STOP = "linkup.tiny.dancer.action.STOP"
        const val ACTION_RESTART = "linkup.tiny.dancer.action.RESTART"

        fun start(context: Context) {
            val intent = Intent(context, SftpForegroundService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, SftpForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(intent)
            }.onFailure { e ->
                Log.w(TAG, "Failed to deliver stop action; falling back to stopService", e)
                runCatching {
                    context.stopService(Intent(context, SftpForegroundService::class.java))
                }.onFailure { fallbackError ->
                    Log.w(TAG, "Fallback stopService also failed", fallbackError)
                }
            }
        }

        fun restart(context: Context) {
            val intent = Intent(context, SftpForegroundService::class.java).apply {
                action = ACTION_RESTART
            }
            context.startForegroundService(intent)
        }
    }
}
