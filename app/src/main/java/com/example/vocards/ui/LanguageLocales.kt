package com.example.vocards.ui

import com.example.vocards.data.PopularLanguagesList
import java.util.Locale

/** Resolves a language name ("Bengali"), code ("bn") or tag ("en-GB") to TTS locales, best first. */
object LanguageLocales {

    private val preferredTags: Map<String, List<String>> = mapOf(
        "ar" to listOf("ar-SA", "ar-EG", "ar"),
        "bn" to listOf("bn-BD", "bn-IN", "bn"),
        "de" to listOf("de-DE", "de"),
        "el" to listOf("el-GR", "el"),
        "en" to listOf("en-US", "en-GB", "en"),
        "es" to listOf("es-ES", "es-US", "es-MX", "es"),
        "fa" to listOf("fa-IR", "fa"),
        "fr" to listOf("fr-FR", "fr-CA", "fr"),
        "he" to listOf("he-IL", "he"),
        "hi" to listOf("hi-IN", "hi"),
        "id" to listOf("id-ID", "id"),
        "it" to listOf("it-IT", "it"),
        "ja" to listOf("ja-JP", "ja"),
        "ko" to listOf("ko-KR", "ko"),
        "mr" to listOf("mr-IN", "mr"),
        "ms" to listOf("ms-MY", "ms"),
        "nl" to listOf("nl-NL", "nl"),
        "pa" to listOf("pa-IN", "pa"),
        "pl" to listOf("pl-PL", "pl"),
        "pt" to listOf("pt-PT", "pt-BR", "pt"),
        "ru" to listOf("ru-RU", "ru"),
        "sv" to listOf("sv-SE", "sv"),
        "ta" to listOf("ta-IN", "ta"),
        "te" to listOf("te-IN", "te"),
        "th" to listOf("th-TH", "th"),
        "tr" to listOf("tr-TR", "tr"),
        "uk" to listOf("uk-UA", "uk"),
        "ur" to listOf("ur-PK", "ur-IN", "ur"),
        "vi" to listOf("vi-VN", "vi"),
        "zh" to listOf("zh-CN", "zh-TW", "zh")
    )

    /** Two-letter language code for a name, code or tag. "Bengali" -> "bn", "en-GB" -> "en". */
    fun languageCode(input: String): String {
        val clean = input.trim().lowercase().replace('_', '-')
        PopularLanguagesList.firstOrNull { it.first.lowercase() == clean }?.let { return it.second }
        return clean.substringBefore('-')
    }

    /** Candidate locales, most specific first. A region the caller asked for (en-GB) wins. */
    fun candidates(input: String): List<Locale> {
        val clean = input.trim().replace('_', '-')
        if (clean.isEmpty()) return listOf(Locale.US)
        val code = languageCode(clean)
        val tags = LinkedHashSet<String>()
        if (clean.contains('-')) tags += clean
        tags += preferredTags[code] ?: listOf(code)
        return tags.map { Locale.forLanguageTag(it) }
    }
}
