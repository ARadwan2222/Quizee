package com.example.vocards.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vocards.data.Vocad
import com.example.vocards.ui.theme.*
import java.text.DateFormat
import java.util.Date

/** Picks a random word, avoiding [previousId] when there is more than one word. */
fun pickGlanceWord(vocads: List<Vocad>, previousId: Int?): Vocad? {
    if (vocads.isEmpty()) return null
    if (vocads.size == 1) return vocads.first()
    return vocads.filter { it.id != previousId }.random()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockScreenGlanceScreen(
    viewModel: VocadViewModel,
    onSpeak: (String, String?) -> Unit,
    onBack: () -> Unit
) {
    val allVocads by viewModel.allVocadsState.collectAsState()
    val projects by viewModel.projectsState.collectAsState()

    // null = all projects
    var projectFilter by remember { mutableStateOf<Int?>(null) }
    val pool = remember(allVocads, projectFilter) {
        if (projectFilter == null) allVocads else allVocads.filter { it.projectId == projectFilter }
    }
    var current by remember { mutableStateOf<Vocad?>(null) }
    var revealed by remember { mutableStateOf(false) }

    // Re-pick when the pool changes (filter changed or words were added/removed).
    LaunchedEffect(pool) {
        if (current == null || pool.none { it.id == current?.id }) {
            current = pickGlanceWord(pool, null)
            revealed = false
        }
    }
    val project = projects.firstOrNull { it.id == current?.projectId }
    val time = remember(current) { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()) }
    val date = remember(current) { DateFormat.getDateInstance(DateFormat.FULL).format(Date()) }

    Scaffold(
        containerColor = QuizeeDarkBg,
        topBar = {
            TopAppBar(
                title = { Text("Glance", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(time, fontSize = 56.sp, fontWeight = FontWeight.Light, color = Color.White)
            Text(date, color = QuizeeSecondaryText, textAlign = TextAlign.Center)

            // Project filter chips
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlanceChip("All", projectFilter == null) { projectFilter = null }
                projects.forEach { p -> GlanceChip(p.name, projectFilter == p.id) { projectFilter = p.id } }
            }

            val word = current
            Card(
                modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp).clickable(enabled = word != null) { revealed = !revealed },
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = QuizeeCardBg),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (word == null) {
                        Text("No words yet. Add some to a project first.", color = Color.White, textAlign = TextAlign.Center)
                    } else {
                        project?.let { Text("${it.fromLanguage} \u2192 ${it.toLanguage}", color = QuizeeAccent, style = MaterialTheme.typography.labelMedium) }
                        Text(word.word, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                        if (revealed) {
                            Text(word.definition, style = MaterialTheme.typography.titleLarge, color = QuizeeToolLight, textAlign = TextAlign.Center)
                            word.example?.takeIf { it.isNotBlank() }?.let {
                                Text("\"$it\"", fontStyle = FontStyle.Italic, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center)
                            }
                        } else {
                            Text("Tap to show the meaning", color = QuizeeSecondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        current?.let { w -> onSpeak(w.word, project?.fromLanguage) }
                    },
                    enabled = current != null,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.VolumeUp, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Listen")
                }
                Button(
                    onClick = { current = pickGlanceWord(pool, current?.id); revealed = false },
                    enabled = pool.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Next word")
                }
            }

            Text(
                "A quick way to see one word at a time. Pick a project above or keep All.",
                style = MaterialTheme.typography.bodySmall,
                color = QuizeeSecondaryText,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GlanceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = QuizeeCardBg,
            labelColor = Color.White,
            selectedContainerColor = QuizeeAccent,
            selectedLabelColor = Color.White
        )
    )
}
