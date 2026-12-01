package com.example.vocards.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LanguageLocalesTest {
    @Test fun nameMapsToCode() = assertEquals("bn", LanguageLocales.languageCode("Bengali"))
    @Test fun nameIsCaseInsensitive() = assertEquals("ar", LanguageLocales.languageCode("  arabic "))
    @Test fun tagKeepsLanguage() = assertEquals("en", LanguageLocales.languageCode("en-GB"))
    @Test fun underscoreTagWorks() = assertEquals("pt", LanguageLocales.languageCode("pt_BR"))
    @Test fun codePassesThrough() = assertEquals("de", LanguageLocales.languageCode("de"))

    @Test fun requestedRegionComesFirst() {
        assertEquals(Locale.forLanguageTag("en-GB"), LanguageLocales.candidates("en-GB").first())
    }

    @Test fun nameGivesPreferredRegionFirst() {
        assertEquals(Locale.forLanguageTag("ar-SA"), LanguageLocales.candidates("Arabic").first())
    }

    @Test fun everyCandidateIsOfTheSameLanguage() {
        assertTrue(LanguageLocales.candidates("German").all { it.language == "de" })
    }

    @Test fun blankFallsBackToUs() = assertEquals(listOf(Locale.US), LanguageLocales.candidates(" "))
}
