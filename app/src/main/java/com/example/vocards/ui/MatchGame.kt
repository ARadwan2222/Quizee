package com.example.vocards.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vocards.data.Vocad
import com.example.vocards.ui.theme.QuizeeAccent
import com.example.vocards.ui.theme.QuizeeCardBg
import kotlinx.coroutines.delay

const val MATCH_PAIRS_PER_ROUND = 6

/** One tile on the match board. A word tile and a definition tile of the same vocad share [pairId]. */
data class MatchTile(val key: String, val pairId: Int, val text: String)

/** Builds a shuffled board from up to [MATCH_PAIRS_PER_ROUND] vocads. */
fun buildMatchTiles(vocads: List<Vocad>, pairs: Int = MATCH_PAIRS_PER_ROUND): List<MatchTile> =
    vocads.shuffled().take(pairs).flatMap {
        listOf(
            MatchTile("w${it.id}", it.id, it.word),
            MatchTile("d${it.id}", it.id, it.definition)
        )
    }.shuffled()

fun formatMatchTime(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
fun MatchGame(vocads: List<Vocad>, onFinish: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    val tiles = remember(vocads, round) { buildMatchTiles(vocads) }
    var selected by remember(round) { mutableStateOf<MatchTile?>(null) }
    var wrong by remember(round) { mutableStateOf<Set<String>>(emptySet()) }
    var matched by remember(round) { mutableStateOf<Set<Int>>(emptySet()) }
    var mistakes by remember(round) { mutableIntStateOf(0) }
    var seconds by remember(round) { mutableIntStateOf(0) }
    val totalPairs = tiles.size / 2
    val done = totalPairs > 0 && matched.size == totalPairs

    LaunchedEffect(round, done) {
        while (!done) {
            delay(1000)
            seconds++
        }
    }

    // Clear the red "wrong" highlight shortly after a bad guess.
    LaunchedEffect(wrong) {
        if (wrong.isNotEmpty()) {
            delay(500)
            wrong = emptySet()
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Time ${formatMatchTime(seconds)}", color = Color.White)
            Text("${matched.size}/$totalPairs pairs", color = Color.White)
            Text("Mistakes $mistakes", color = Color.White)
        }

        if (done) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("All matched!", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text("${formatMatchTime(seconds)} with $mistakes mistake(s)", color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(24.dp))
                Button(onClick = { round++ }, modifier = Modifier.fillMaxWidth()) { Text("Play again") }
                OutlinedButton(onClick = onFinish, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tiles, key = { it.key }) { tile ->
                    val isMatched = tile.pairId in matched
                    val color = when {
                        tile.key in wrong -> Color(0xFFB3261E)
                        selected?.key == tile.key -> QuizeeAccent
                        else -> QuizeeCardBg
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth().height(88.dp).alpha(if (isMatched) 0.25f else 1f),
                        colors = CardDefaults.cardColors(containerColor = color),
                        onClick = {
                            if (isMatched || tile.key in wrong) return@Card
                            val first = selected
                            when {
                                first == null -> selected = tile
                                first.key == tile.key -> selected = null
                                first.pairId == tile.pairId -> {
                                    matched = matched + tile.pairId
                                    selected = null
                                }
                                else -> {
                                    mistakes++
                                    wrong = setOf(first.key, tile.key)
                                    selected = null
                                }
                            }
                        }
                    ) {
                        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                tile.text,
                                color = Color.White,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
