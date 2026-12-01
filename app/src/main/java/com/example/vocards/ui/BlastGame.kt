package com.example.vocards.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vocards.data.Vocad
import com.example.vocards.ui.theme.QuizeeAccent
import com.example.vocards.ui.theme.QuizeeCardBg

const val BLAST_LIVES = 3
const val BLAST_OPTIONS = 4

/** Time (ms) the word takes to fall; shrinks as the score grows, never below 4s. */
fun blastDurationMs(score: Int): Int = maxOf(4000, 9000 - score * 300)

/** The correct definition plus up to [count]-1 distinct wrong ones, shuffled. */
fun buildBlastOptions(vocads: List<Vocad>, target: Vocad, count: Int = BLAST_OPTIONS): List<String> {
    val wrong = vocads.filter { it.id != target.id && it.definition != target.definition }
        .map { it.definition }.distinct().shuffled().take(count - 1)
    return (wrong + target.definition).shuffled()
}

@Composable
fun BlastGame(vocads: List<Vocad>, onFinish: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    var lives by remember(round) { mutableIntStateOf(BLAST_LIVES) }
    var score by remember(round) { mutableIntStateOf(0) }
    var questionNo by remember(round) { mutableIntStateOf(0) }
    val deck = remember(vocads, round) { vocads.shuffled() }
    val target = deck[questionNo % deck.size]
    val options = remember(target, questionNo, round) { buildBlastOptions(vocads, target) }
    val fall = remember { Animatable(0f) }
    var areaHeightPx by remember { mutableIntStateOf(0) }
    var cardHeightPx by remember { mutableIntStateOf(0) }
    var flashWrong by remember(questionNo, round) { mutableStateOf<String?>(null) }
    val gameOver = lives <= 0

    fun resolve(correct: Boolean) {
        if (correct) score++ else lives--
        questionNo++
    }

    LaunchedEffect(questionNo, round, gameOver) {
        if (gameOver) return@LaunchedEffect
        fall.snapTo(0f)
        fall.animateTo(1f, tween(blastDurationMs(score), easing = LinearEasing))
        resolve(false) // reached the bottom
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Score $score", color = Color.White)
            Text("Lives " + "\u2764".repeat(lives.coerceAtLeast(0)), color = Color.White)
        }

        if (gameOver) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Game over", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text("You blasted $score word(s)", color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(24.dp))
                Button(onClick = { round++ }, modifier = Modifier.fillMaxWidth()) { Text("Play again") }
                OutlinedButton(onClick = onFinish, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        } else {
            Box(
                Modifier.weight(1f).heightIn(min = 120.dp).fillMaxWidth().onSizeChanged { areaHeightPx = it.height }
            ) {
                val travel = (areaHeightPx - cardHeightPx).coerceAtLeast(0)
                Card(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, (fall.value * travel).toInt()) }
                        .onSizeChanged { cardHeightPx = it.height },
                    colors = CardDefaults.cardColors(containerColor = QuizeeAccent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        target.word,
                        Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                        color = Color.White,
                        fontSize = 24.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            options.forEach { option ->
                val isWrong = flashWrong == option
                Button(
                    onClick = {
                        if (option == target.definition) resolve(true)
                        else { flashWrong = option; resolve(false) }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWrong) Color(0xFFB3261E) else QuizeeCardBg,
                        contentColor = Color.White
                    )
                ) {
                    Text(option, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
