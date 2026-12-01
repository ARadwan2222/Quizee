package com.example.vocards.ui

import com.example.vocards.data.Vocad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlanceScreenTest {
    private fun words(n: Int) = (1..n).map { Vocad(id = it, projectId = 1, word = "w$it", definition = "d$it") }

    @Test
    fun emptyListGivesNull() = assertNull(pickGlanceWord(emptyList(), null))

    @Test
    fun singleWordIsAlwaysReturned() = assertEquals(1, pickGlanceWord(words(1), 1)?.id)

    @Test
    fun neverRepeatsThePreviousWord() {
        val list = words(5)
        repeat(200) { assertNotEquals(3, pickGlanceWord(list, 3)?.id) }
    }
}
