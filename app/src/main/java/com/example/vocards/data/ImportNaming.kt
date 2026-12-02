package com.example.vocards.data

import java.net.URI
import java.net.URLDecoder

/** Builds project names for imports so each import is named after its source. */
object ImportNaming {
    const val DEFAULT_PASTE = "Imported"
    const val DEFAULT_FILE = "Imported File"
    const val DEFAULT_URL = "Web Import"
    private const val MAX_LENGTH = 80

    /** "My Words.pdf" -> "My Words". Falls back to [DEFAULT_FILE] when no usable name exists. */
    fun fromFileName(fileName: String?): String {
        val base = fileName.orEmpty().trim().substringAfterLast('/').substringAfterLast('\\').trim()
        val withoutExtension = base.substringBeforeLast('.', base).trim()
        return clean(withoutExtension.ifBlank { base }, DEFAULT_FILE)
    }

    /** "https://site.com/lists/animals.txt" -> "animals"; falls back to the host, then [DEFAULT_URL]. */
    fun fromUrl(url: String?): String {
        val uri = try {
            URI(url.orEmpty().trim())
        } catch (e: Exception) {
            return DEFAULT_URL
        }
        val segment = uri.path.orEmpty().trimEnd('/').substringAfterLast('/')
        if (segment.isNotBlank()) {
            val decoded = try {
                URLDecoder.decode(segment, "UTF-8")
            } catch (e: Exception) {
                segment
            }
            val name = fromFileName(decoded)
            if (name != DEFAULT_FILE) return name
        }
        val host = uri.host.orEmpty().removePrefix("www.")
        return clean(host, DEFAULT_URL)
    }

    /** One name -> that name; several -> "first +N more". */
    fun forMany(names: List<String>): String = when (names.size) {
        0 -> DEFAULT_FILE
        1 -> names[0]
        else -> clean("${names[0]} +${names.size - 1} more", DEFAULT_FILE)
    }

    private fun clean(value: String, fallback: String): String {
        val collapsed = value.replace(Regex("\\s+"), " ").trim()
        if (collapsed.isEmpty()) return fallback
        return if (collapsed.length > MAX_LENGTH) collapsed.take(MAX_LENGTH).trimEnd() else collapsed
    }
}
