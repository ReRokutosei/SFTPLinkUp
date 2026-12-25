package linkup.tiny.dancer.service

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import linkup.tiny.dancer.R
import linkup.tiny.dancer.sftp.SftpServerStatus
import linkup.tiny.dancer.sftp.SftpStateHub

class SftpTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        when (SftpStateHub.status.value) {
            is SftpServerStatus.Running,
            is SftpServerStatus.Starting -> SftpForegroundService.stop(this)
            is SftpServerStatus.Stopped,
            is SftpServerStatus.Error -> SftpForegroundService.start(this)
        }
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        when (val status = SftpStateHub.status.value) {
            is SftpServerStatus.Running -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = getString(R.string.app_name)
                tile.subtitle = ":${status.port}"
            }
            is SftpServerStatus.Starting -> {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.label = getString(R.string.app_name)
                tile.subtitle = getString(R.string.status_starting)
            }
            is SftpServerStatus.Error -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = getString(R.string.app_name)
                tile.subtitle = getString(R.string.status_error)
            }
            is SftpServerStatus.Stopped -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = getString(R.string.app_name)
                tile.subtitle = getString(R.string.status_stopped)
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestSync(context: Context) {
            try {
                requestListeningState(
                    context,
                    ComponentName(context, SftpTileService::class.java),
                )
            } catch (_: Exception) {
            }
        }
    }
}
