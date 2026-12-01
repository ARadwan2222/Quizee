package com.example.vocards.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.vocards.data.PopularLanguagesList
import com.example.vocards.ui.theme.QuizeeAccent
import com.example.vocards.ui.theme.QuizeeButtonBg
import com.example.vocards.ui.theme.QuizeeCardBg
import com.example.vocards.ui.theme.QuizeeSecondaryText

/**
 * The one language picker used by every dialog (new collection, import), so they look the same.
 * [selected] is a language name such as "English"; the list is [PopularLanguagesList].
 */
@Composable
fun LanguageDropdown(
    label: String,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(
            onClick = { expanded = true },
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            color = QuizeeButtonBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(label, color = QuizeeSecondaryText, style = MaterialTheme.typography.labelSmall)
                Text(
                    selected,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = QuizeeCardBg,
            modifier = Modifier.heightIn(max = 360.dp)
        ) {
            PopularLanguagesList.forEach { (name, _) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            name,
                            color = if (name == selected) QuizeeAccent else Color.White,
                            fontWeight = if (name == selected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = { onSelect(name); expanded = false }
                )
            }
        }
    }
}
