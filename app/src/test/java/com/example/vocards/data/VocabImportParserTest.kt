package com.example.vocards.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VocabImportParserTest {

    private fun parse(text: String) = VocabImportParser.parse(text, projectId = 7)

    @Test
    fun jsonArray_parsesWordsAndExamples() {
        val result = parse("""[{"word":"cat","definition":"a pet","example":"The cat sleeps"},{"word":"dog","definition":"another pet"}]""")
        assertEquals(2, result.size)
        assertEquals("cat", result[0].word)
        assertEquals("The cat sleeps", result[0].example)
        assertNull(result[1].example)
        assertTrue(result.all { it.projectId == 7 })
    }

    @Test
    fun jsonObject_withWordsKey() {
        val result = parse("""{"words":[{"word":"a","definition":"b"}]}""")
        assertEquals(1, result.size)
    }

    @Test
    fun jsonObject_withVocadsKey() {
        val result = parse("""{"vocads":[{"word":"a","definition":"b"}]}""")
        assertEquals(1, result.size)
    }

    @Test
    fun json_alternativeKeys_termAndMeaning() {
        val result = parse("""[{"term":"hola","meaning":"hello"}]""")
        assertEquals("hola", result.single().word)
        assertEquals("hello", result.single().definition)
    }

    @Test
    fun json_skipsIncompleteItems() {
        val result = parse("""[{"word":"ok","definition":"fine"},{"word":"","definition":"x"},{"word":"y"},"junk"]""")
        assertEquals(1, result.size)
    }

    @Test
    fun json_withoutKnownKey_returnsEmpty() {
        assertTrue(parse("""{"other":[]}""").isEmpty())
    }

    @Test
    fun malformedJson_fallsBackToLines() {
        val result = parse("[hello - world")
        assertEquals(1, result.size)
        assertEquals("[hello", result[0].word)
        assertEquals("world", result[0].definition)
    }

    @Test
    fun lines_dashSeparator() {
        val result = parse("cat - a pet\ndog - another pet")
        assertEquals(listOf("cat", "dog"), result.map { it.word })
    }

    @Test
    fun lines_tabSeparator() {
        val result = parse("cat\ta pet")
        assertEquals("a pet", result.single().definition)
    }

    @Test
    fun lines_thirdColumnIsExample() {
        val result = parse("cat, a pet, The cat sleeps")
        assertEquals("The cat sleeps", result.single().example)
    }

    @Test
    fun lines_blankAndSingleColumnLinesAreIgnored() {
        val result = parse("\n   \nonlyword\ncat - a pet\n")
        assertEquals(1, result.size)
    }

    @Test
    fun lines_blankExampleBecomesNull() {
        val result = parse("cat - a pet - ")
        assertNull(result.single().example)
    }

    @Test
    fun emptyInput_returnsEmpty() {
        assertTrue(parse("").isEmpty())
    }
}
