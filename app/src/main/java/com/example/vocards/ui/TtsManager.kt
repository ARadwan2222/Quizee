package com.example.vocards.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

class TtsManager(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile private var isInitialized = false
    private var pendingText: Pair<String, String?>? = null
    private var currentLocale: Locale = Locale.US
    private val reportedMissing = mutableSetOf<String>()
    private val waiters = ConcurrentHashMap<String, () -> Unit>()
    private val counter = AtomicInteger()

    /** Called once per language when the TTS engine has no voice for it. */
    var onVoiceUnavailable: ((String) -> Unit)? = null

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) { utteranceId?.let { waiters.remove(it)?.invoke() } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { utteranceId?.let { waiters.remove(it)?.invoke() } }
                    override fun onError(utteranceId: String?, errorCode: Int) { utteranceId?.let { waiters.remove(it)?.invoke() } }
                })
                isInitialized = true
                applyLocaleForLanguage(currentLocale.toLanguageTag())
                pendingText?.let { (text, lang) ->
                    speak(text, lang)
                    pendingText = null
                }
            } else {
                Log.e("TtsManager", "Initialization failed")
            }
        }
    }

    private fun detectLanguageFromScript(text: String): String? {
        var hasArabic = false
        var hasCyrillic = false
        var hasDevanagari = false
        var hasJapanese = false
        var hasKorean = false
        var hasChinese = false
        var hasHebrew = false

        for (ch in text) {
            val code = ch.code
            when {
                code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x08A0..0x08FF -> hasArabic = true
                code in 0x0400..0x04FF -> hasCyrillic = true
                code in 0x0900..0x097F -> hasDevanagari = true
                code in 0x3040..0x30FF -> hasJapanese = true
                code in 0xAC00..0xD7AF -> hasKorean = true
                code in 0x4E00..0x9FFF -> hasChinese = true
                code in 0x0590..0x05FF -> hasHebrew = true
            }
        }

        return when {
            hasArabic -> "ar"
            hasJapanese -> "ja"
            hasKorean -> "ko"
            hasChinese -> "zh"
            hasDevanagari -> "hi"
            hasCyrillic -> "ru"
            hasHebrew -> "he"
            else -> null
        }
    }

    fun getCandidateLocales(langInput: String): List<Locale> = LanguageLocales.candidates(langInput)

    /** Returns true when the engine accepted one of the language's locales. */
    private fun applyLocaleForLanguage(langInput: String): Boolean {
        for (loc in getCandidateLocales(langInput)) {
            val res = tts?.setLanguage(loc)
            if (res != null && res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                return true
            }
        }
        Log.w("TtsManager", "TTS engine missing voice data for language: $langInput")
        return false
    }

    fun setLanguage(langCode: String) {
        currentLocale = getCandidateLocales(langCode).firstOrNull() ?: Locale.US
        if (isInitialized) {
            applyLocaleForLanguage(langCode)
        }
    }

    /**
     * Picks the language to read [text] in. The selected language wins, except when it is a
     * Latin-script language but the text is clearly another script (Arabic, Cyrillic, CJK...).
     * Projects often store "en" for both sides, and reading Arabic with an English voice is garbage.
     */
    private fun effectiveLanguage(text: String, lang: String?): String {
        val explicit = lang?.takeIf { it.isNotBlank() }
        val detected = detectLanguageFromScript(text)
        return when {
            explicit == null -> detected ?: currentLocale.toLanguageTag()
            detected != null && LanguageLocales.languageCode(explicit) in LATIN_SCRIPT_LANGUAGES -> detected
            else -> explicit
        }
    }

    /** Starts speaking; returns false when nothing was spoken (no voice for the language). */
    private fun speakInternal(text: String, lang: String?, utteranceId: String): Boolean {
        val effectiveLang = effectiveLanguage(text, lang)
        if (!applyLocaleForLanguage(effectiveLang)) {
            // Don't read it with whatever voice was set last: that would be mispronounced.
            if (reportedMissing.add(effectiveLang)) onVoiceUnavailable?.invoke(effectiveLang)
            return false
        }
        return tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) == TextToSpeech.SUCCESS
    }

    /** Speaks [text] in [lang] (a language name, code or tag). */
    fun speak(text: String, lang: String? = null) {
        if (!isInitialized) {
            pendingText = Pair(text, lang)
            return
        }
        speakInternal(text, lang, "VocardsTTS-${counter.incrementAndGet()}")
    }

    /**
     * Speaks [text] and returns when it has finished (or immediately if it can't be spoken).
     * Cancelling the caller stops the speech.
     */
    suspend fun speakAndAwait(text: String, lang: String?) {
        withTimeoutOrNull(3_000) { while (!isInitialized) delay(50) } ?: return
        val id = "VocardsTTS-${counter.incrementAndGet()}"
        withTimeoutOrNull(MAX_UTTERANCE_MS) {
            suspendCancellableCoroutine<Unit> { cont ->
                waiters[id] = { if (cont.isActive) cont.resume(Unit) }
                cont.invokeOnCancellation {
                    waiters.remove(id)
                    tts?.stop()
                }
                if (!speakInternal(text, lang, id)) {
                    waiters.remove(id)
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
        waiters.remove(id)
    }

    fun stop() {
        tts?.stop()
    }

    fun shutDown() {
        tts?.stop()
        tts?.shutdown()
    }

    private companion object {
        const val MAX_UTTERANCE_MS = 30_000L
        val LATIN_SCRIPT_LANGUAGES = setOf(
            "en", "es", "fr", "de", "it", "pt", "tr", "nl", "pl", "sv", "id", "ms", "vi"
        )
    }
}
