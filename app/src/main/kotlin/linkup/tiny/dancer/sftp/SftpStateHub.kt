package linkup.tiny.dancer.sftp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant

sealed interface SftpServerStatus {
    data object Stopped : SftpServerStatus
    data object Starting : SftpServerStatus
    data class Running(
        val port: Int,
        val startedAt: Instant,
        val activeClients: List<String> = emptyList(),
        val hostKeyFingerprint: String = "",
        val idleStopAt: Instant? = null,
    ) : SftpServerStatus
    data class Error(val message: String) : SftpServerStatus
}

object SftpStateHub {
    private val _status = MutableStateFlow<SftpServerStatus>(SftpServerStatus.Stopped)
    val status: StateFlow<SftpServerStatus> = _status.asStateFlow()

    fun update(status: SftpServerStatus) {
        _status.value = status
    }

    fun updateClients(clients: List<String>, idleStopAt: Instant? = null) {
        val current = _status.value
        if (current is SftpServerStatus.Running) {
            _status.value = current.copy(activeClients = clients, idleStopAt = idleStopAt)
        }
    }
}
