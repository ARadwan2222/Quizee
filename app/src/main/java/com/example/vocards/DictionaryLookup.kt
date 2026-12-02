package com.example.vocards

import com.example.vocards.ui.LanguageLocales
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** What the home-screen dictionary shows for one lookup. */
data class DictionaryResult(
    val word: String,
    val translation: String?,
    val definition: String?,
    val example: String?
)

/**
 * Looks a word up between two languages (names such as "German" or codes).
 * Translation comes from the free MyMemory service, so the text is sent to a third party.
 * An English definition is added when either side is English. Returns null when nothing was found
 * or the network is unavailable.
 */
suspend fun lookUpWord(word: String, fromLanguage: String, toLanguage: String): DictionaryResult? {
    val text = word.trim()
    if (text.isEmpty()) return null
    val from = LanguageLocales.languageCode(fromLanguage)
    val to = LanguageLocales.languageCode(toLanguage)

    val translation = if (from == to) null else translate(text, from, to)
    if (from != to && translation == null) {
        // Translation failed; an English word can still get a definition.
        if (from != "en") return null
    }

    val englishWord = when {
        from == "en" -> text
        to == "en" -> translation
        else -> null
    }
    val definition = englishWord?.let { fetchDefinition(it) }
    if (translation == null && definition == null) return null
    return DictionaryResult(text, translation, definition?.first, definition?.second)
}

private suspend fun translate(text: String, from: String, to: String): String? = withContext(Dispatchers.IO) {
    var conn: HttpURLConnection? = null
    try {
        val q = java.net.URLEncoder.encode(text, "UTF-8")
        conn = (URL("https://api.mymemory.translated.net/get?q=$q&langpair=$from|$to").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        if (conn.responseCode != 200) return@withContext null
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        if (json.optInt("responseStatus", 200) != 200) return@withContext null
        val result = json.optJSONObject("responseData")?.optString("translatedText").orEmpty().trim()
        // The service echoes the input or returns an error sentence when it has no answer.
        if (result.isEmpty() || result.equals(text, ignoreCase = true) || result.startsWith("MYMEMORY", ignoreCase = true)) null
        else result
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}
