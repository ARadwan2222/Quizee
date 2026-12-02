package com.example.vocards

import com.example.vocards.ui.LanguageLocales
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import kotlinx.coroutines.async
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** What the home-screen dictionary shows for one lookup. */
data class DictionaryResult(
    val word: String,
    val translation: String?,
    val definition: String?,
    val example: String?
)

sealed class LookupOutcome {
    data class Found(val result: DictionaryResult) : LookupOutcome()
    data class Failed(val message: String) : LookupOutcome()
}

/**
 * Looks a word up between two languages (names such as "German" or codes).
 *
 * Translation runs on the device with Google ML Kit, so the word is not sent anywhere. Each language
 * pack (about 30 MB) is downloaded once, which needs a connection; after that it works offline.
 * When either side is English, an English definition is added if the dictionary service can be
 * reached. It is optional and silently skipped offline.
 *
 * [onStatus] is told when a language pack is being downloaded so the UI can say so.
 */
suspend fun lookUpWord(
    word: String,
    fromLanguage: String,
    toLanguage: String,
    onStatus: (String) -> Unit = {}
): LookupOutcome {
    val text = word.trim()
    if (text.isEmpty()) return LookupOutcome.Failed("Type a word first.")
    val from = LanguageLocales.languageCode(fromLanguage)
    val to = LanguageLocales.languageCode(toLanguage)

    var translation: String? = null
    var earlyDefinition: kotlinx.coroutines.Deferred<Pair<String, String?>?>? = null
    if (from != to) {
        val mlFrom = TranslateLanguage.fromLanguageTag(from)
        val mlTo = TranslateLanguage.fromLanguageTag(to)
        if (mlFrom == null || mlTo == null) {
            val unsupported = if (mlFrom == null) fromLanguage else toLanguage
            return LookupOutcome.Failed("Offline translation isn't available for $unsupported.")
        }
        val translator = translatorFor(mlFrom, mlTo)
        if (!readyPairs.contains("$mlFrom>$mlTo")) {
            if (!isDownloaded(mlFrom) || !isDownloaded(mlTo)) onStatus("Downloading language packs (first time only)...")
            try {
                translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                readyPairs.add("$mlFrom>$mlTo")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                return LookupOutcome.Failed("The $fromLanguage → $toLanguage language pack isn't downloaded yet. Connect to the internet once to download it.")
            }
        }
        // An English source word needs no translation first, so look its definition up at the same time.
        val result = kotlinx.coroutines.coroutineScope {
            if (from == "en") earlyDefinition = async { fetchDefinition(text) }
            try {
                translator.translate(text).await().trim().ifBlank { null }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        translation = result
        if (translation == null) return LookupOutcome.Failed("Couldn't translate \"$text\".")
    }

    val definition = when {
        earlyDefinition != null -> earlyDefinition!!.await()
        from == "en" -> fetchDefinition(text)
        to == "en" -> translation?.let { fetchDefinition(it) }
        else -> null
    }
    return LookupOutcome.Found(DictionaryResult(text, translation, definition?.first, definition?.second))
}

private val readyPairs = mutableSetOf<String>()
private var cachedKey: String? = null
private var cachedTranslator: com.google.mlkit.nl.translate.Translator? = null

/** Keeps the translator for the current pair loaded, so repeat lookups don't reload the model. */
@Synchronized
private fun translatorFor(from: String, to: String): com.google.mlkit.nl.translate.Translator {
    val key = "$from>$to"
    if (key == cachedKey) cachedTranslator?.let { return it }
    cachedTranslator?.close()
    val t = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build())
    cachedKey = key
    cachedTranslator = t
    return t
}

private suspend fun isDownloaded(mlCode: String): Boolean = try {
    RemoteModelManager.getInstance().isModelDownloaded(TranslateRemoteModel.Builder(mlCode).build()).await()
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    false
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
