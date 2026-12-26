package linkup.tiny.dancer.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import linkup.tiny.dancer.BuildConfig
import linkup.tiny.dancer.R
import linkup.tiny.dancer.sftp.SftpServerStatus
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Duration
import java.time.Instant

@Composable
fun SftpMainScreen(
    viewModel: MainViewModel,
    onRequestLocalNetworkPermission: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val status by viewModel.serverStatus.collectAsStateWithLifecycle()
    val endpoints by viewModel.endpoints.collectAsStateWithLifecycle()
    val hasStoragePermission by viewModel.hasStoragePermission.collectAsStateWithLifecycle()
    val hasLocalNetworkPermission by viewModel.hasLocalNetworkPermission.collectAsStateWithLifecycle()
    val isIgnoringBatteryOptimizations by viewModel.isIgnoringBatteryOptimizations.collectAsStateWithLifecycle()
    val keySummary by viewModel.keySummary.collectAsStateWithLifecycle()

    var showPassword by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var editingUsername by remember { mutableStateOf(false) }
    var editingPassword by remember { mutableStateOf(false) }
    var editingKeys by remember { mutableStateOf(false) }
    var editingPort by remember { mutableStateOf(false) }
    var editingRoot by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshEnvironment()
    }

    val copyToClipboard: (String) -> Unit = { text ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("SFTP", text))
        Toast.makeText(
            context,
            context.getString(R.string.copied_toast, text),
            Toast.LENGTH_SHORT,
        ).show()
    }

    val maybeNotifyRestarted: (Boolean) -> Unit = { restarted ->
        if (restarted) {
            Toast.makeText(context, context.getString(R.string.restart_hint), Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showInfoDialog = true }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Info),
                        contentDescription = stringResource(R.string.action_info),
                        tint = MiuixTheme.colorScheme.onBackground,
                    )
                }
                IconButton(onClick = { viewModel.refreshEnvironment() }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = MiuixTheme.colorScheme.onBackground,
                    )
                }
            }
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = paddingValues.calculateTopPadding() + 4.dp,
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HeroStatusCard(
                    status = status,
                    configuredPort = settings.port,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.toggleServer()
                    },
                )
            }

            if (!hasStoragePermission) {
                item {
                    PermissionCard(
                        title = stringResource(R.string.permission_title),
                        summary = stringResource(R.string.permission_summary),
                        onGrant = {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                data = "package:${context.packageName}".toUri()
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            }
                        },
                    )
                }
            }

            if (!hasLocalNetworkPermission) {
                item {
                    PermissionCard(
                        title = stringResource(R.string.local_network_permission_title),
                        summary = stringResource(R.string.local_network_permission_summary),
                        onGrant = onRequestLocalNetworkPermission,
                    )
                }
            }

            if (!isIgnoringBatteryOptimizations) {
                item {
                    PermissionCard(
                        title = stringResource(R.string.battery_optimization_title),
                        summary = stringResource(R.string.battery_optimization_summary),
                        isRequired = false,
                        onGrant = {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = "package:${context.packageName}".toUri()
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.section_connection))
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (endpoints.isEmpty()) {
                        BasicComponent(
                            title = stringResource(R.string.no_local_ip),
                        )
                    } else {
                        val activePort = (status as? SftpServerStatus.Running)?.port ?: settings.port
                        endpoints.forEachIndexed { index, endpoint ->
                            val url = "sftp://${settings.username}@${endpoint.ipv4}:$activePort"
                            BasicComponent(
                                title = url,
                                summary = endpoint.ifaceName,
                                onClick = { copyToClipboard(url) },
                                endActions = {
                                    Text(
                                        text = stringResource(R.string.action_copy),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.primary,
                                    )
                                },
                            )
                            if (index < endpoints.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }

            if (status is SftpServerStatus.Running) {
                val running = status as SftpServerStatus.Running
                item {
                    SmallTitle(text = stringResource(R.string.section_clients))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        if (running.activeClients.isEmpty()) {
                            var remainingSeconds by remember(running.idleStopAt) {
                                mutableLongStateOf(
                                    running.idleStopAt?.let {
                                        Duration.between(Instant.now(), it).seconds.coerceAtLeast(0L)
                                    } ?: -1L,
                                )
                            }
                            LaunchedEffect(running.idleStopAt) {
                                val deadline = running.idleStopAt ?: return@LaunchedEffect
                                while (true) {
                                    remainingSeconds = Duration.between(Instant.now(), deadline).seconds.coerceAtLeast(0L)
                                    if (remainingSeconds == 0L) break
                                    delay(500L)
                                }
                            }
                            val emptyTitle = if (remainingSeconds >= 0L) {
                                stringResource(R.string.clients_empty_countdown, formatCountdown(remainingSeconds))
                            } else {
                                stringResource(R.string.clients_empty)
                            }
                            Text(
                                text = emptyTitle,
                                style = MiuixTheme.textStyles.headline1.copy(fontFeatureSettings = "tnum"),
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                            )
                        } else {
                            running.activeClients.forEachIndexed { index, client ->
                                BasicComponent(title = client)
                                if (index < running.activeClients.lastIndex) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.section_auth))
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.pref_username),
                        endActions = {
                            Text(
                                text = settings.username,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            )
                        },
                        onClick = { editingUsername = true },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    BasicComponent(
                        title = stringResource(R.string.pref_password),
                        summary = if (showPassword) settings.password else stringResource(R.string.pref_password_masked),
                        onClick = { editingPassword = true },
                        endActions = {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = stringResource(if (showPassword) R.string.action_hide else R.string.action_show),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { showPassword = !showPassword },
                                )
                                Text(
                                    text = stringResource(R.string.action_copy),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { copyToClipboard(settings.password) },
                                )
                                Text(
                                    text = stringResource(R.string.action_regenerate),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.clickable {
                                        showPassword = true
                                        maybeNotifyRestarted(viewModel.regeneratePassword())
                                    },
                                )
                            }
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    SwitchPreference(
                        title = stringResource(R.string.pref_password_auth),
                        summary = stringResource(R.string.pref_password_auth_summary),
                        checked = settings.passwordAuthEnabled,
                        onCheckedChange = { enabled ->
                            maybeNotifyRestarted(viewModel.updatePasswordAuthEnabled(enabled))
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    val keysSummaryText = when {
                        keySummary.validCount == 0 && keySummary.invalidCount == 0 ->
                            stringResource(R.string.pref_authorized_keys_empty)
                        keySummary.invalidCount > 0 ->
                            stringResource(R.string.pref_authorized_keys_invalid, keySummary.validCount, keySummary.invalidCount)
                        else ->
                            stringResource(R.string.pref_authorized_keys_count, keySummary.validCount)
                    }
                    ArrowPreference(
                        title = stringResource(R.string.pref_authorized_keys),
                        summary = keysSummaryText,
                        onClick = { editingKeys = true },
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.section_server))
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.pref_port),
                        endActions = {
                            Text(
                                text = settings.port.toString(),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            )
                        },
                        onClick = { editingPort = true },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    ArrowPreference(
                        title = stringResource(R.string.pref_root_dir),
                        summary = settings.rootDir,
                        onClick = { editingRoot = true },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    SwitchPreference(
                        title = stringResource(R.string.pref_read_only),
                        summary = stringResource(R.string.pref_read_only_summary),
                        checked = settings.readOnly,
                        onCheckedChange = { readOnly ->
                            maybeNotifyRestarted(viewModel.updateReadOnly(readOnly))
                        },
                    )
                }
            }
        }
        TextInputDialog(
            show = editingUsername,
            title = stringResource(R.string.pref_username),
            label = stringResource(R.string.pref_username),
            initialValue = settings.username,
            onSave = { maybeNotifyRestarted(viewModel.updateUsername(it)) },
            onDismiss = { editingUsername = false },
        )

        TextInputDialog(
            show = editingPassword,
            title = stringResource(R.string.pref_password),
            label = stringResource(R.string.pref_password),
            initialValue = settings.password,
            onSave = { maybeNotifyRestarted(viewModel.updatePassword(it)) },
            onDismiss = { editingPassword = false },
        )

        TextInputDialog(
            show = editingKeys,
            title = stringResource(R.string.pref_authorized_keys),
            label = "ssh-ed25519 AAAA...",
            hint = stringResource(R.string.pref_authorized_keys_hint),
            initialValue = settings.authorizedKeys,
            singleLine = false,
            onSave = { maybeNotifyRestarted(viewModel.updateAuthorizedKeys(it)) },
            onDismiss = { editingKeys = false },
        )

        val invalidPortMsg = stringResource(R.string.error_invalid_port)
        TextInputDialog(
            show = editingPort,
            title = stringResource(R.string.pref_port),
            label = stringResource(R.string.pref_port_hint),
            initialValue = settings.port.toString(),
            validator = { raw ->
                val p = raw.trim().toIntOrNull()
                if (p == null || p !in 1024..65535) invalidPortMsg else null
            },
            onSave = { maybeNotifyRestarted(viewModel.updatePort(it.trim().toInt())) },
            onDismiss = { editingPort = false },
        )

        val fingerprint = (status as? SftpServerStatus.Running)?.hostKeyFingerprint.orEmpty()
        OverlayDialog(
            show = showInfoDialog,
            title = "${stringResource(R.string.app_name)} ${BuildConfig.VERSION_NAME}",
            onDismissRequest = { showInfoDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.info_engine),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.info_fingerprint_label),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = fingerprint.ifEmpty { stringResource(R.string.info_fingerprint_unavailable) },
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (fingerprint.isNotEmpty()) {
                        TextButton(
                            text = stringResource(R.string.action_copy),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = { copyToClipboard(fingerprint) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        text = stringResource(R.string.action_close),
                        onClick = { showInfoDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        TextInputDialog(
            show = editingRoot,
            title = stringResource(R.string.pref_root_dir),
            label = "/storage/emulated/0",
            initialValue = settings.rootDir,
            onSave = { maybeNotifyRestarted(viewModel.updateRootDir(it)) },
            onDismiss = { editingRoot = false },
        )
    }
}

@Composable
private fun HeroStatusCard(
    status: SftpServerStatus,
    configuredPort: Int,
    onToggle: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val isActive = status is SftpServerStatus.Running || status is SftpServerStatus.Starting

    var uptimeSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(status) {
        if (status is SftpServerStatus.Running) {
            while (true) {
                uptimeSeconds = Duration.between(status.startedAt, Instant.now()).seconds.coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            uptimeSeconds = 0L
        }
    }

    val dotColor = when (status) {
        is SftpServerStatus.Running -> Color(0xFF34C759)
        is SftpServerStatus.Starting -> Color(0xFFFF9F0A)
        is SftpServerStatus.Error -> colors.error
        is SftpServerStatus.Stopped -> colors.onSurfaceVariantSummary.copy(alpha = 0.5f)
    }

    val titleText = when (status) {
        is SftpServerStatus.Running -> stringResource(R.string.status_running)
        is SftpServerStatus.Starting -> stringResource(R.string.status_starting)
        is SftpServerStatus.Error -> stringResource(R.string.status_error)
        is SftpServerStatus.Stopped -> stringResource(R.string.status_stopped)
    }

    val subtitleText = when (status) {
        is SftpServerStatus.Running -> {
            val uptime = formatUptime(uptimeSeconds)
            "${stringResource(R.string.status_port_format, status.port)}   ${stringResource(R.string.status_uptime_format, uptime)}"
        }
        is SftpServerStatus.Error -> status.message
        else -> stringResource(R.string.status_port_format, configuredPort)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MiuixTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                        color = if (status is SftpServerStatus.Error) colors.error else colors.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            TextButton(
                text = stringResource(
                    if (isActive) R.string.action_stop else R.string.action_start,
                ),
                colors = if (isActive) {
                    ButtonDefaults.textButtonColors(
                        color = colors.error,
                        textColor = colors.onError,
                    )
                } else {
                    ButtonDefaults.textButtonColors(
                        color = colors.primary,
                        textColor = colors.onPrimary,
                    )
                },
                onClick = onToggle,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    summary: String,
    isRequired: Boolean = true,
    onGrant: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.Medium,
                    color = if (isRequired) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(12.dp))
            TextButton(
                text = stringResource(R.string.action_grant),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = onGrant,
            )
        }
    }
}

private fun formatUptime(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return "%02d:%02d:%02d".format(h, m, s)
}

private fun formatCountdown(totalSeconds: Long): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%02d:%02d".format(m, s)
}
