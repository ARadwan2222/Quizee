package com.example.vocards.ui

import com.example.vocards.data.Vocad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlastGameTest {
    private fun words(n: Int) = (1..n).map { Vocad(id = it, projectId = 1, word = "w$it", definition = "d$it") }

    @Test
    fun optionsContainCorrectAnswerOnceAndAreCapped() {
        val list = words(10)
        val options = buildBlastOptions(list, list[0])
        assertEquals(BLAST_OPTIONS, options.size)
        assertEquals(1, options.count { it == "d1" })
    }

    @Test
    fun fewWordsGiveFewerOptions() {
        val list = words(2)
        assertEquals(2, buildBlastOptions(list, list[0]).size)
        assertEquals(listOf("d1"), buildBlastOptions(words(1), words(1)[0]))
    }

    @Test
    fun duplicateDefinitionsAreNotRepeated() {
        val list = listOf(
            Vocad(id = 1, projectId = 1, word = "a", definition = "same"),
            Vocad(id = 2, projectId = 1, word = "b", definition = "same"),
            Vocad(id = 3, projectId = 1, word = "c", definition = "other")
        )
        assertEquals(listOf("other", "same").sorted(), buildBlastOptions(list, list[0]).sorted())
    }

    @Test
    fun fallGetsFasterButHasAFloor() {
        assertTrue(blastDurationMs(10) < blastDurationMs(0))
        assertEquals(4000, blastDurationMs(1000))
    }
}
