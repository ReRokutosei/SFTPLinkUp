package linkup.tiny.dancer.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import linkup.tiny.dancer.data.LocalEndpoint
import linkup.tiny.dancer.data.NetworkInfoHelper
import linkup.tiny.dancer.data.ServerPrefs
import linkup.tiny.dancer.data.ServerSettings
import linkup.tiny.dancer.service.SftpForegroundService
import linkup.tiny.dancer.sftp.SftpServerStatus
import linkup.tiny.dancer.sftp.SftpStateHub
import linkup.tiny.dancer.sftp.SshAuthorizedKeys

data class KeySummary(
    val validCount: Int,
    val invalidCount: Int,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = ServerPrefs(application)

    private val _settings = MutableStateFlow(prefs.snapshot())
    val settings: StateFlow<ServerSettings> = _settings.asStateFlow()

    val serverStatus: StateFlow<SftpServerStatus> = SftpStateHub.status

    private val _endpoints = MutableStateFlow(NetworkInfoHelper.getLocalIpv4Addresses())
    val endpoints: StateFlow<List<LocalEndpoint>> = _endpoints.asStateFlow()

    private val _hasStoragePermission = MutableStateFlow(Environment.isExternalStorageManager())
    val hasStoragePermission: StateFlow<Boolean> = _hasStoragePermission.asStateFlow()

    private val _hasLocalNetworkPermission = MutableStateFlow(checkLocalNetworkPermission(application))
    val hasLocalNetworkPermission: StateFlow<Boolean> = _hasLocalNetworkPermission.asStateFlow()

    private val _isIgnoringBatteryOptimizations = MutableStateFlow(checkBatteryOptimizationIgnored(application))
    val isIgnoringBatteryOptimizations: StateFlow<Boolean> = _isIgnoringBatteryOptimizations.asStateFlow()

    private val _keySummary = MutableStateFlow(computeKeySummary(_settings.value.authorizedKeys))
    val keySummary: StateFlow<KeySummary> = _keySummary.asStateFlow()

    fun refreshEnvironment() {
        val app = getApplication<Application>()
        _hasStoragePermission.value = Environment.isExternalStorageManager()
        _hasLocalNetworkPermission.value = checkLocalNetworkPermission(app)
        _isIgnoringBatteryOptimizations.value = checkBatteryOptimizationIgnored(app)
        _endpoints.value = NetworkInfoHelper.getLocalIpv4Addresses()
        val snap = prefs.snapshot()
        _settings.value = snap
        _keySummary.value = computeKeySummary(snap.authorizedKeys)
    }

    fun toggleServer() {
        val app = getApplication<Application>()
        when (serverStatus.value) {
            is SftpServerStatus.Running,
            is SftpServerStatus.Starting -> SftpForegroundService.stop(app)
            is SftpServerStatus.Stopped,
            is SftpServerStatus.Error -> SftpForegroundService.start(app)
        }
    }

    fun restartServerIfRunning(): Boolean {
        val running = serverStatus.value is SftpServerStatus.Running
        if (running) {
            SftpForegroundService.restart(getApplication())
        }
        return running
    }

    fun updateUsername(value: String): Boolean {
        prefs.username = value
        return commitSettings()
    }

    fun updatePassword(value: String): Boolean {
        prefs.password = value
        return commitSettings()
    }

    fun regeneratePassword(): Boolean {
        prefs.regeneratePassword()
        return commitSettings()
    }

    fun updatePasswordAuthEnabled(enabled: Boolean): Boolean {
        prefs.passwordAuthEnabled = enabled
        return commitSettings()
    }

    fun updateAuthorizedKeys(raw: String): Boolean {
        prefs.authorizedKeys = raw
        _keySummary.value = computeKeySummary(raw)
        return commitSettings()
    }

    fun updatePort(port: Int): Boolean {
        prefs.port = port
        return commitSettings()
    }

    fun updateRootDir(path: String): Boolean {
        prefs.rootDir = path
        return commitSettings()
    }

    fun updateReadOnly(readOnly: Boolean): Boolean {
        prefs.readOnly = readOnly
        return commitSettings()
    }

    private fun commitSettings(): Boolean {
        _settings.value = prefs.snapshot()
        return restartServerIfRunning()
    }

    private fun checkLocalNetworkPermission(app: Application): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.ACCESS_LOCAL_NETWORK,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private fun checkBatteryOptimizationIgnored(app: Application): Boolean =
        app.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(app.packageName)
            ?: true

    private fun computeKeySummary(raw: String): KeySummary {
        val parsed = SshAuthorizedKeys.parse(raw)
        return KeySummary(validCount = parsed.keys.size, invalidCount = parsed.invalidLines.size)
    }
}
