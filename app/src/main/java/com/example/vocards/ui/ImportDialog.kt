package com.example.vocards.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.vocards.data.ImportNaming
import com.example.vocards.data.PopularLanguagesList
import com.example.vocards.ui.theme.QuizeeAccent
import com.example.vocards.ui.theme.QuizeeButtonBg
import com.example.vocards.ui.theme.QuizeeCardBg
import com.example.vocards.ui.theme.QuizeeSecondaryText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

private enum class ImportSource { PASTE, FILE, URL }

/**
 * Import words from pasted text, a file or an https link.
 *
 * @param targetProjectId add to this project, or create a new project named after the source when null.
 * @param onImported called once with the number of imported words; the caller should close the dialog.
 */
@Composable
fun ImportDialog(
    viewModel: VocadViewModel,
    targetProjectId: Int?,
    onDismiss: () -> Unit,
    onImported: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var source by remember { mutableStateOf(ImportSource.PASTE) }
    var text by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var fromLang by remember { mutableStateOf("English") }
    var toLang by remember { mutableStateOf("Arabic") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileUri = uri
            fileName = FileImportHelper.displayName(context, uri)
            error = null
        }
    }

    val urlInvalid = source == ImportSource.URL && url.isNotBlank() && !url.trim().startsWith("https://", ignoreCase = true)
    val canImport = !busy && when (source) {
        ImportSource.PASTE -> text.isNotBlank()
        ImportSource.FILE -> fileUri != null
        ImportSource.URL -> url.isNotBlank() && !urlInvalid
    }

    fun startImport() {
        scope.launch {
            busy = true
            error = null
            try {
                val count = when (source) {
                    ImportSource.PASTE -> viewModel.importText(text, ImportNaming.DEFAULT_PASTE, fromLang, toLang, targetProjectId)
                    ImportSource.FILE -> {
                        val uri = fileUri ?: throw IllegalStateException("Choose a file first")
                        val content = FileImportHelper.extractText(context, uri)
                            ?: throw IllegalStateException("Couldn't read this file")
                        viewModel.importText(content, ImportNaming.fromFileName(fileName), fromLang, toLang, targetProjectId)
                    }
                    ImportSource.URL -> viewModel.importUrl(url, ImportNaming.fromUrl(url), fromLang, toLang, targetProjectId)
                }
                onImported(count)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                error = "Couldn't download that link. Check the address and your connection."
            } catch (e: Exception) {
                error = e.message ?: "Import failed"
            } finally {
                busy = false
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = QuizeeAccent,
        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
        focusedLabelColor = QuizeeAccent,
        unfocusedLabelColor = QuizeeSecondaryText,
        cursorColor = QuizeeAccent
    )

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = QuizeeCardBg,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                if (targetProjectId == null) "Import words" else "Add words",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(ImportSource.PASTE, "Paste", Icons.Default.ContentPaste),
                        Triple(ImportSource.FILE, "File", Icons.Default.Description),
                        Triple(ImportSource.URL, "Link", Icons.Default.Link)
                    ).forEach { (item, label, icon) ->
                        FilterChip(
                            selected = source == item,
                            enabled = !busy,
                            onClick = { source = item; error = null },
                            label = { Text(label) },
                            leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = QuizeeSecondaryText,
                                iconColor = QuizeeSecondaryText,
                                selectedContainerColor = QuizeeAccent,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            )
                        )
                    }
                }

                if (targetProjectId == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LanguageDropdown("From", fromLang, { fromLang = it }, Modifier.weight(1f), enabled = !busy)
                        IconButton(enabled = !busy, onClick = { val t = fromLang; fromLang = toLang; toLang = t }) {
                            Icon(Icons.AutoMirrored.Filled.CompareArrows, "Swap languages", tint = QuizeeAccent)
                        }
                        LanguageDropdown("To", toLang, { toLang = it }, Modifier.weight(1f), enabled = !busy)
                    }
                }

                when (source) {
                    ImportSource.PASTE -> OutlinedTextField(
                        value = text,
                        onValueChange = { text = it; error = null },
                        label = { Text("One per line: word - meaning") },
                        enabled = !busy,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().height(160.dp)
                    )
                    ImportSource.FILE -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = {
                                picker.launch(
                                    arrayOf(
                                        "text/plain",
                                        "application/pdf",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/msword",
                                        "application/json"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.FileUpload, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (fileUri == null) "Choose a file" else "Choose another file")
                        }
                        Text(
                            fileName ?: "TXT, PDF, DOCX or JSON",
                            color = if (fileName == null) QuizeeSecondaryText else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (fileName != null && targetProjectId == null) {
                            Text(
                                "Project name: ${ImportNaming.fromFileName(fileName)}",
                                color = QuizeeSecondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    ImportSource.URL -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it; error = null },
                            label = { Text("https:// link") },
                            isError = urlInvalid,
                            supportingText = { if (urlInvalid) Text("Only https:// links are supported") },
                            singleLine = true,
                            enabled = !busy,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (url.isNotBlank() && !urlInvalid && targetProjectId == null) {
                            Text(
                                "Project name: ${ImportNaming.fromUrl(url)}",
                                color = QuizeeSecondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                error?.let {
                    Text(it, color = Color(0xFFF87171), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canImport,
                onClick = { startImport() },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = QuizeeAccent,
                    contentColor = Color.White,
                    disabledContainerColor = QuizeeButtonBg,
                    disabledContentColor = QuizeeSecondaryText
                )
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Importing...")
                } else {
                    Text("Import")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel", color = QuizeeSecondaryText) }
        }
    )
}

@Composable
private fun LanguageDropdown(
    label: String,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier,
    enabled: Boolean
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
                Text(selected, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PopularLanguagesList.forEach { (name, _) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(name); expanded = false })
            }
        }
    }
}
