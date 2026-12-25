package linkup.tiny.dancer.sftp

import org.apache.sshd.common.config.keys.PublicKeyEntry
import org.apache.sshd.common.config.keys.PublicKeyEntryResolver
import java.security.PublicKey

data class ParsedAuthorizedKeys(
    val keys: List<PublicKey>,
    val invalidLines: List<Int>,
)

object SshAuthorizedKeys {
    fun parse(raw: String): ParsedAuthorizedKeys {
        val keys = mutableListOf<PublicKey>()
        val invalidLines = mutableListOf<Int>()
        raw.lineSequence().forEachIndexed { idx, line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachIndexed
            val parsed = runCatching {
                val entry = PublicKeyEntry.parsePublicKeyEntry(trimmed) ?: return@runCatching null
                entry.resolvePublicKey(null, emptyMap(), PublicKeyEntryResolver.FAILING)
            }.getOrNull()
            if (parsed != null) {
                keys.add(parsed)
            } else {
                invalidLines.add(idx + 1)
            }
        }
        return ParsedAuthorizedKeys(keys = keys, invalidLines = invalidLines)
    }
}
