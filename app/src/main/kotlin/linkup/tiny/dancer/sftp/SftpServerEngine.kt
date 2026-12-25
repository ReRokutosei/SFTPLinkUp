package linkup.tiny.dancer.sftp

import org.apache.sshd.common.config.keys.KeyUtils
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory
import org.apache.sshd.common.session.Session
import org.apache.sshd.common.session.SessionListener
import org.apache.sshd.common.util.security.SecurityUtils
import org.apache.sshd.server.SshServer
import org.apache.sshd.server.auth.password.PasswordAuthenticator
import org.apache.sshd.server.auth.pubkey.PublickeyAuthenticator
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider
import org.apache.sshd.sftp.server.SftpSubsystemFactory
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.security.PublicKey
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class SftpEngineConfig(
    val bindHost: String = "0.0.0.0",
    val port: Int,
    val username: String,
    val password: String,
    val passwordAuthEnabled: Boolean,
    val authorizedKeys: List<PublicKey>,
    val rootDir: Path,
    val hostKeyFile: Path,
    val homeDir: Path,
    val readOnly: Boolean,
)

class SftpServerEngine(
    private val config: SftpEngineConfig,
    private val onClientsChanged: (List<String>) -> Unit = {},
    private val onSessionError: (Throwable) -> Unit = {},
) {
    private var sshd: SshServer? = null
    private val activeSessions = ConcurrentHashMap<Session, String>()

    val boundPort: Int
        get() = sshd?.port ?: config.port

    var hostKeyFingerprint: String = ""
        private set

    fun start() {
        check(sshd == null) { "SFTP server is already running" }
        require(config.passwordAuthEnabled || config.authorizedKeys.isNotEmpty()) {
            "Enable password login or add at least one valid SSH public key."
        }
        require(Files.isDirectory(config.rootDir)) {
            "Root directory does not exist: ${config.rootDir}"
        }

        // Apache MINA SSHD falls back to user.home in several places.
        System.setProperty("user.home", config.homeDir.toString())
        config.hostKeyFile.parent?.let { Files.createDirectories(it) }

        val hostKeyProvider = SimpleGeneratorHostKeyProvider(config.hostKeyFile).apply {
            algorithm = if (SecurityUtils.isEDDSACurveSupported()) {
                SecurityUtils.EDDSA
            } else {
                KeyUtils.EC_ALGORITHM
            }
        }
        val keyPairs = hostKeyProvider.loadKeys(null)
        hostKeyFingerprint = keyPairs.firstOrNull()?.public?.let { KeyUtils.getFingerPrint(it) }.orEmpty()

        val expectedUser = config.username.toByteArray(StandardCharsets.UTF_8)
        val expectedPass = config.password.toByteArray(StandardCharsets.UTF_8)

        val server = SshServer.setUpDefaultServer().apply {
            host = config.bindHost
            port = config.port
            this.keyPairProvider = hostKeyProvider

            passwordAuthenticator = PasswordAuthenticator { username, password, _ ->
                if (!config.passwordAuthEnabled || expectedPass.isEmpty()) {
                    return@PasswordAuthenticator false
                }
                constantTimeEquals(expectedUser, username.toByteArray(StandardCharsets.UTF_8)) &&
                    constantTimeEquals(expectedPass, password.toByteArray(StandardCharsets.UTF_8))
            }

            publickeyAuthenticator = PublickeyAuthenticator { username, key, _ ->
                if (config.authorizedKeys.isEmpty()) {
                    return@PublickeyAuthenticator false
                }
                if (!constantTimeEquals(expectedUser, username.toByteArray(StandardCharsets.UTF_8))) {
                    return@PublickeyAuthenticator false
                }
                config.authorizedKeys.any { allowed -> KeyUtils.compareKeys(allowed, key) }
            }

            fileSystemFactory = VirtualFileSystemFactory(config.rootDir.toAbsolutePath().normalize())

            val sftpFactory = SftpSubsystemFactory.Builder()
                .withFileSystemAccessor(AndroidSftpFileSystemAccessor(readOnly = config.readOnly))
                .build()
            subsystemFactories = Collections.singletonList(sftpFactory)

            addSessionListener(object : SessionListener {
                override fun sessionEvent(session: Session, event: SessionListener.Event) {
                    if (event == SessionListener.Event.Authenticated) {
                        val remote = session.ioSession?.remoteAddress?.toString()?.removePrefix("/") ?: "unknown"
                        this@SftpServerEngine.activeSessions[session] = remote
                        emitClients()
                    }
                }

                override fun sessionClosed(session: Session) {
                    if (this@SftpServerEngine.activeSessions.remove(session) != null) {
                        emitClients()
                    }
                }

                override fun sessionException(session: Session, t: Throwable) {
                    onSessionError(t)
                }
            })
        }

        server.start()
        sshd = server
    }

    fun stop() {
        val current = sshd ?: return
        sshd = null
        activeSessions.clear()
        onClientsChanged(emptyList())
        try {
            current.stop(true)
        } catch (_: Throwable) {
        }
    }

    private fun emitClients() {
        onClientsChanged(activeSessions.values.sorted())
    }

    companion object {
        private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean =
            MessageDigest.isEqual(a, b)
    }
}
