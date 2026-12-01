package com.example.vocards.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Parses raw imported text (JSON or delimited lines) into [Vocad]s. No I/O, no Android dependencies besides org.json. */
object VocabImportParser {

    private val SEPARATORS = listOf(" - ", "\t", ":", ",")

    fun parse(rawText: String, projectId: Int): List<Vocad> {
        val trimmed = rawText.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            try {
                return parseJson(trimmed, projectId)
            } catch (e: JSONException) {
                // Not valid JSON: fall back to line-based parsing
            }
        }
        return parseLines(rawText, projectId)
    }

    private fun parseJson(text: String, projectId: Int): List<Vocad> {
        val array = if (text.startsWith("[")) {
            JSONArray(text)
        } else {
            val json = JSONObject(text)
            json.optJSONArray("words") ?: json.optJSONArray("vocads") ?: JSONArray()
        }
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val word = obj.optString("word", obj.optString("term", ""))
            val definition = obj.optString("definition", obj.optString("meaning", ""))
            if (word.isBlank() || definition.isBlank()) null
            else Vocad(
                projectId = projectId,
                word = word,
                definition = definition,
                example = obj.optString("example", "").ifBlank { null }
            )
        }
    }

    private fun parseLines(text: String, projectId: Int): List<Vocad> =
        text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.mapNotNull { line ->
            val separator = SEPARATORS.maxByOrNull { line.split(it).size } ?: " - "
            val parts = line.split(separator)
            if (parts.size < 2) return@mapNotNull null
            val word = parts[0].trim()
            val definition = parts[1].trim()
            if (word.isBlank() || definition.isBlank()) null
            else Vocad(
                projectId = projectId,
                word = word,
                definition = definition,
                example = parts.getOrNull(2)?.trim()?.ifBlank { null }
            )
        }.toList()
}
