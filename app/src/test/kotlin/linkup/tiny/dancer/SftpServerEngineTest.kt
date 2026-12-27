package linkup.tiny.dancer

import linkup.tiny.dancer.sftp.SftpEngineConfig
import linkup.tiny.dancer.sftp.SftpServerEngine
import linkup.tiny.dancer.sftp.SshAuthorizedKeys
import org.apache.sshd.client.SshClient
import org.apache.sshd.client.keyverifier.AcceptAllServerKeyVerifier
import org.apache.sshd.common.config.keys.KeyUtils
import org.apache.sshd.common.config.keys.writer.openssh.OpenSSHKeyPairResourceWriter
import org.apache.sshd.sftp.client.SftpClient
import org.apache.sshd.sftp.client.SftpClientFactory
import org.apache.sshd.sftp.client.extensions.CopyFileExtension
import org.apache.sshd.sftp.common.SftpConstants
import org.apache.sshd.sftp.common.SftpException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.security.KeyPairGenerator
import java.time.Instant
import java.util.concurrent.TimeUnit

class SftpServerEngineTest {
    @get:Rule
    val tempDir = TemporaryFolder()

    private fun startServer(
        readOnly: Boolean = false,
        passwordAuthEnabled: Boolean = true,
        authorizedKeysRaw: String = "",
        onClientsChanged: (List<String>) -> Unit = {},
    ): Pair<SftpServerEngine, java.nio.file.Path> {
        val root = tempDir.root.toPath().resolve("root").also { Files.createDirectories(it) }
        val home = tempDir.root.toPath().resolve("home").also { Files.createDirectories(it) }
        val hostKey = tempDir.root.toPath().resolve("host_key")
        val parsed = SshAuthorizedKeys.parse(authorizedKeysRaw)
        val engine = SftpServerEngine(
            config = SftpEngineConfig(
                bindHost = "127.0.0.1",
                port = 0,
                username = "linkup",
                password = "secret-password",
                passwordAuthEnabled = passwordAuthEnabled,
                authorizedKeys = parsed.keys,
                rootDir = root,
                hostKeyFile = hostKey,
                homeDir = home,
                readOnly = readOnly,
            ),
            onClientsChanged = onClientsChanged,
        )
        engine.start()
        return engine to root
    }

    @Test
    fun passwordAuthAndExactMtimePreservationWork() {
        val clientEvents = java.util.Collections.synchronizedList(mutableListOf<List<String>>())
        val (engine, root) = startServer(onClientsChanged = { clientEvents.add(it) })
        val expectedInstant = Instant.parse("2026-12-25T09:08:32Z")
        val file = root.resolve("sample.txt")
        Files.writeString(file, "hello sftp")
        Files.setLastModifiedTime(file, FileTime.from(expectedInstant))

        try {
            SshClient.setUpDefaultClient().apply {
                serverKeyVerifier = AcceptAllServerKeyVerifier.INSTANCE
                start()
            }.use { client ->
                val session = client.connect("linkup", "127.0.0.1", engine.boundPort)
                    .verify(5, TimeUnit.SECONDS).session
                session.use {
                    it.addPasswordIdentity("secret-password")
                    assertTrue(it.auth().verify(5, TimeUnit.SECONDS).isSuccess)

                    SftpClientFactory.instance().createSftpClient(it).use { sftp ->
                        val attrs = sftp.stat("/sample.txt")
                        assertEquals(expectedInstant.epochSecond, attrs.modifyTime.to(TimeUnit.SECONDS))

                        sftp.write("/uploaded.txt").use { out ->
                            out.write("uploaded-data".toByteArray(StandardCharsets.UTF_8))
                        }
                        assertEquals("uploaded-data", Files.readString(root.resolve("uploaded.txt")))
                    }
                }
            }
        } finally {
            engine.stop()
        }
        assertTrue(engine.hostKeyFingerprint.isNotBlank())
        assertTrue("Expected active client event", clientEvents.any { it.isNotEmpty() })
        assertTrue("Expected empty client list after close", clientEvents.lastOrNull()?.isEmpty() == true)
    }

    @Test
    fun publicKeyAuthWorksWhenPasswordDisabled() {
        val kp = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val out = ByteArrayOutputStream()
        OpenSSHKeyPairResourceWriter.INSTANCE.writePublicKey(kp, "test@linux", out)
        val openSshPub = out.toString(StandardCharsets.UTF_8)

        val parsed = SshAuthorizedKeys.parse("# comment\n$openSshPub\ninvalid key line\n")
        assertEquals(1, parsed.keys.size)
        assertEquals(1, parsed.invalidLines.size)
        assertTrue(KeyUtils.compareKeys(kp.public, parsed.keys.first()))

        val (engine, _) = startServer(
            passwordAuthEnabled = false,
            authorizedKeysRaw = openSshPub,
        )
        try {
            SshClient.setUpDefaultClient().apply {
                serverKeyVerifier = AcceptAllServerKeyVerifier.INSTANCE
                start()
            }.use { client ->
                // Wrong password rejected when password auth is disabled
                val pwSession = client.connect("linkup", "127.0.0.1", engine.boundPort)
                    .verify(5, TimeUnit.SECONDS).session
                pwSession.use {
                    it.addPasswordIdentity("secret-password")
                    val rejected = try {
                        !it.auth().verify(5, TimeUnit.SECONDS).isSuccess
                    } catch (_: org.apache.sshd.common.SshException) {
                        true
                    }
                    assertTrue("Expected password auth to be rejected", rejected)
                }

                // Public key succeeds
                val keySession = client.connect("linkup", "127.0.0.1", engine.boundPort)
                    .verify(5, TimeUnit.SECONDS).session
                keySession.use {
                    it.addPublicKeyIdentity(kp)
                    assertTrue(it.auth().verify(5, TimeUnit.SECONDS).isSuccess)
                }
            }
        } finally {
            engine.stop()
        }
    }

    @Test
    fun readOnlyModeBlocksWritesButAllowsReads() {
        val (engine, root) = startServer(readOnly = true)
        Files.writeString(root.resolve("readme.txt"), "read-only-content")
        try {
            SshClient.setUpDefaultClient().apply {
                serverKeyVerifier = AcceptAllServerKeyVerifier.INSTANCE
                start()
            }.use { client ->
                val session = client.connect("linkup", "127.0.0.1", engine.boundPort)
                    .verify(5, TimeUnit.SECONDS).session
                session.use {
                    it.addPasswordIdentity("secret-password")
                    assertTrue(it.auth().verify(5, TimeUnit.SECONDS).isSuccess)

                    SftpClientFactory.instance().createSftpClient(it).use { sftp ->
                        val content = sftp.read("/readme.txt").use { input ->
                            String(input.readAllBytes(), StandardCharsets.UTF_8)
                        }
                        assertEquals("read-only-content", content)

                        try {
                            sftp.mkdir("/blocked-dir")
                            fail("Expected mkdir to fail in read-only mode")
                        } catch (_: SftpException) {
                            // Expected
                        }

                        try {
                            sftp.write("/blocked.txt").use { it.write("no".toByteArray()) }
                            fail("Expected write to fail in read-only mode")
                        } catch (_: SftpException) {
                            // Expected
                        }
                    }
                }
            }
        } finally {
            engine.stop()
        }
    }

    @Test
    fun readOnlyModeBlocksCopyAndAttributeUpdates() {
        val (engine, root) = startServer(readOnly = true)
        Files.writeString(root.resolve("readme.txt"), "read-only-content")
        try {
            SshClient.setUpDefaultClient().apply {
                serverKeyVerifier = AcceptAllServerKeyVerifier.INSTANCE
                start()
            }.use { client ->
                val session = client.connect("linkup", "127.0.0.1", engine.boundPort)
                    .verify(5, TimeUnit.SECONDS).session
                session.use {
                    it.addPasswordIdentity("secret-password")
                    assertTrue(it.auth().verify(5, TimeUnit.SECONDS).isSuccess)

                    SftpClientFactory.instance().createSftpClient(it).use { sftp ->
                        val copyExt = sftp.getExtension(CopyFileExtension::class.java)
                        assertNotNull("Expected copy-file extension", copyExt)
                        try {
                            copyExt.copyFile("/readme.txt", "/copied.txt", false)
                            fail("Expected copy-file to fail in read-only mode")
                        } catch (e: SftpException) {
                            assertEquals(SftpConstants.SSH_FX_PERMISSION_DENIED, e.status)
                        }
                        assertFalse(Files.exists(root.resolve("copied.txt")))

                        try {
                            sftp.setStat("/readme.txt", SftpClient.Attributes().perms(0b110_000_000))
                            fail("Expected setStat permissions to fail in read-only mode")
                        } catch (e: SftpException) {
                            assertEquals(SftpConstants.SSH_FX_PERMISSION_DENIED, e.status)
                        }
                    }
                }
            }
        } finally {
            engine.stop()
        }
    }
}
