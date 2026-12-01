package com.example.vocards.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Translates short phrases with the free MyMemory service (no API key; the text is sent to that service). */
object Translator {

    /** Returns the translation, or null when the languages are equal or the lookup failed. */
    suspend fun translate(text: String, fromLang: String, toLang: String): String? = withContext(Dispatchers.IO) {
        val from = LanguageLocales.languageCode(fromLang)
        val to = LanguageLocales.languageCode(toLang)
        val query = text.trim().take(MAX_CHARS)
        if (query.isEmpty() || from == to) return@withContext null
        var conn: HttpURLConnection? = null
        try {
            val q = URLEncoder.encode(query, "UTF-8")
            val pair = URLEncoder.encode("$from|$to", "UTF-8")
            conn = (URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parse(body, query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /** Extracts the translated text; null when the service reported an error or echoed the input. */
    internal fun parse(body: String, original: String): String? {
        val json = JSONObject(body)
        if (json.optInt("responseStatus", 200) != 200) return null
        val translated = json.optJSONObject("responseData")?.optString("translatedText").orEmpty().trim()
        if (translated.isEmpty() || translated.equals(original, ignoreCase = true)) return null
        return translated
    }

    private const val MAX_CHARS = 400
}
