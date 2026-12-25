package linkup.tiny.dancer.data

import android.content.Context
import android.os.Environment
import java.security.SecureRandom

data class ServerSettings(
    val username: String,
    val password: String,
    val passwordAuthEnabled: Boolean,
    val authorizedKeys: String,
    val port: Int,
    val rootDir: String,
    val readOnly: Boolean,
)

class ServerPrefs(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        if (!prefs.contains(KEY_PASSWORD)) {
            prefs.edit().putString(KEY_PASSWORD, generatePassword()).apply()
        }
        if (!prefs.contains(KEY_ROOT_DIR)) {
            prefs.edit().putString(KEY_ROOT_DIR, defaultRootDir()).apply()
        }
    }

    var username: String
        get() = prefs.getString(KEY_USERNAME, DEFAULT_USERNAME)?.ifBlank { DEFAULT_USERNAME } ?: DEFAULT_USERNAME
        set(value) {
            prefs.edit().putString(KEY_USERNAME, value.trim().ifEmpty { DEFAULT_USERNAME }).apply()
        }

    var password: String
        get() = prefs.getString(KEY_PASSWORD, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_PASSWORD, value).apply()
        }

    var passwordAuthEnabled: Boolean
        get() = prefs.getBoolean(KEY_PASSWORD_AUTH, true)
        set(value) {
            prefs.edit().putBoolean(KEY_PASSWORD_AUTH, value).apply()
        }

    var authorizedKeys: String
        get() = prefs.getString(KEY_AUTHORIZED_KEYS, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_AUTHORIZED_KEYS, value).apply()
        }

    var port: Int
        get() = prefs.getInt(KEY_PORT, DEFAULT_PORT).coerceIn(1024, 65535)
        set(value) {
            prefs.edit().putInt(KEY_PORT, value.coerceIn(1024, 65535)).apply()
        }

    var rootDir: String
        get() = prefs.getString(KEY_ROOT_DIR, defaultRootDir())?.ifBlank { defaultRootDir() } ?: defaultRootDir()
        set(value) {
            prefs.edit().putString(KEY_ROOT_DIR, value.trim().ifEmpty { defaultRootDir() }).apply()
        }

    var readOnly: Boolean
        get() = prefs.getBoolean(KEY_READ_ONLY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_READ_ONLY, value).apply()
        }

    fun snapshot(): ServerSettings = ServerSettings(
        username = username,
        password = password,
        passwordAuthEnabled = passwordAuthEnabled,
        authorizedKeys = authorizedKeys,
        port = port,
        rootDir = rootDir,
        readOnly = readOnly,
    )

    fun regeneratePassword(): String {
        val next = generatePassword()
        password = next
        return next
    }

    companion object {
        private const val PREFS_NAME = "sftp_link_up_prefs"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_PASSWORD_AUTH = "password_auth_enabled"
        private const val KEY_AUTHORIZED_KEYS = "authorized_keys"
        private const val KEY_PORT = "port"
        private const val KEY_ROOT_DIR = "root_dir"
        private const val KEY_READ_ONLY = "read_only"

        const val DEFAULT_USERNAME = "linkup"
        const val DEFAULT_PORT = 2222

        private const val PASSWORD_ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val PASSWORD_LENGTH = 12
        private val random = SecureRandom()

        fun generatePassword(): String = buildString(PASSWORD_LENGTH) {
            repeat(PASSWORD_LENGTH) {
                append(PASSWORD_ALPHABET[random.nextInt(PASSWORD_ALPHABET.length)])
            }
        }

        fun defaultRootDir(): String =
            Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
    }
}
