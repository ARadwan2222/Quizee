package com.example.vocards.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslatorTest {
    @Test fun returnsTranslatedText() {
        val body = """{"responseData":{"translatedText":"مرحبا"},"responseStatus":200}"""
        assertEquals("مرحبا", Translator.parse(body, "hello"))
    }

    @Test fun errorStatusGivesNull() {
        val body = """{"responseData":{"translatedText":"x"},"responseStatus":429}"""
        assertNull(Translator.parse(body, "hello"))
    }

    @Test fun echoedInputGivesNull() {
        val body = """{"responseData":{"translatedText":"Hello"},"responseStatus":200}"""
        assertNull(Translator.parse(body, "hello"))
    }

    @Test fun missingDataGivesNull() = assertNull(Translator.parse("""{"responseStatus":200}""", "hello"))
}
