package su.some.gettexteditor.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.CharacterCodingException

internal object CatalogIO {
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val charset = Regex("""(?im)^Content-Type:[^\r\n]*\bcharset\s*=\s*"?([^;\s"]+)""")

    fun read(input: InputStream): List<PoEntry> {
        // Providers can report an unknown or inaccurate size. Bound the stream itself.
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= MAX_BYTES) { "File exceeds 8 MiB" }
            bytes.write(buffer, 0, count)
        }
        val text = try {
            bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            throw IllegalArgumentException("Convert this file to UTF-8 before editing")
        }
        val entries = PoParser.parse(text)
        require(entries.any { !it.isCommentOnly }) { "No gettext messages found" }
        entries.firstOrNull { it.isHeader }?.let { validateHeader(it.msgstr) }
        return entries
    }

    fun validateHeader(header: String) {
        val name = charset.find(header)?.groupValues?.get(1) ?: return
        // Untranslated POT templates conventionally use the literal placeholder CHARSET.
        require(name.uppercase() in setOf("UTF-8", "UTF8", "CHARSET")) {
            "Convert this file to UTF-8 before editing"
        }
    }

    fun encode(entries: List<PoEntry>): ByteArray {
        val bytes = PoWriter.write(entries).encodeToByteArray(throwOnInvalidSequence = true)
        require(bytes.size <= MAX_BYTES) { "Edited file exceeds 8 MiB" }
        return bytes
    }
}
