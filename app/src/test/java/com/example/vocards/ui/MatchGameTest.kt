package com.example.vocards.ui

import com.example.vocards.data.Vocad
import org.junit.Assert.assertEquals
import org.junit.Test

class MatchGameTest {
    private fun words(n: Int) = (1..n).map { Vocad(id = it, projectId = 1, word = "w$it", definition = "d$it") }

    @Test
    fun boardHasTwoTilesPerPairAndCapsAtSix() {
        assertEquals(MATCH_PAIRS_PER_ROUND * 2, buildMatchTiles(words(20)).size)
    }

    @Test
    fun smallProjectUsesAllWords() {
        assertEquals(6, buildMatchTiles(words(3)).size)
    }

    @Test
    fun everyPairIdAppearsExactlyTwice() {
        val counts = buildMatchTiles(words(10)).groupingBy { it.pairId }.eachCount()
        assertEquals(setOf(2), counts.values.toSet())
    }

    @Test
    fun emptyProjectGivesEmptyBoard() {
        assertEquals(0, buildMatchTiles(emptyList()).size)
    }

    @Test
    fun formatsTime() {
        assertEquals("1:05", formatMatchTime(65))
        assertEquals("0:09", formatMatchTime(9))
    }
}
