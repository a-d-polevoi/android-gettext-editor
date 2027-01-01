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
            if (bytes.size() + count > MAX_BYTES) throw CatalogException(CatalogProblem.FILE_TOO_LARGE)
            bytes.write(buffer, 0, count)
        }
        val text = try {
            bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            throw CatalogException(CatalogProblem.ENCODING)
        }
        val entries = PoParser.parse(text)
        if (entries.none { !it.isCommentOnly }) throw CatalogException(CatalogProblem.EMPTY_CATALOG)
        entries.firstOrNull { it.isHeader }?.let { validateHeader(it.msgstr) }
        return entries
    }

    fun validateHeader(header: String) {
        val name = charset.find(header)?.groupValues?.get(1) ?: return
        // Untranslated POT templates conventionally use the literal placeholder CHARSET.
        if (name.uppercase() !in setOf("UTF-8", "UTF8", "CHARSET")) {
            throw CatalogException(CatalogProblem.ENCODING)
        }
    }

    fun validateTranslation(entry: PoEntry) {
        if ('\u0000' in entry.msgstr || entry.msgstrPlurals.any { '\u0000' in it }) {
            throw CatalogException(CatalogProblem.NUL_CHARACTER)
        }
    }

    fun encode(entries: List<PoEntry>): ByteArray {
        entries.forEach(::validateTranslation)
        val bytes = PoWriter.write(entries).encodeToByteArray(throwOnInvalidSequence = true)
        if (bytes.size > MAX_BYTES) throw CatalogException(CatalogProblem.EDIT_TOO_LARGE)
        return bytes
    }
}
