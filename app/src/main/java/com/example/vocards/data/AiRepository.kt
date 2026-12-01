package com.example.vocards.data

import com.example.vocards.BuildConfig
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class AiRepository(private var apiKey: String) {

    private companion object {
        const val MODEL_NAME = "gemini-1.5-flash"
        val PLACEHOLDER_KEYS = setOf(
            "SYSTEM_DIRECT_CONNECT", "YOUR_API_KEY_HERE", "Verified_Account", "Mobile_Verified"
        )
    }

    // Fallback library used when the AI call fails
    private val localTrivia = listOf(
        Vocad(0, -1, "What is the capital of France?", "Paris", "Paris is the city of light."),
        Vocad(0, -1, "Which planet is known as the Red Planet?", "Mars", "Mars has a reddish appearance."),
        Vocad(0, -1, "Who painted the Mona Lisa?", "Leonardo da Vinci", "He was a famous polymath."),
        Vocad(0, -1, "What is the largest ocean on Earth?", "Pacific Ocean", "It covers 30% of Earth."),
        Vocad(0, -1, "How many continents are there?", "7", "Africa, Asia, Europe, etc.")
    )

    // Cached model, rebuilt only when the effective key changes
    private var cachedModel: GenerativeModel? = null
    private var cachedKey: String? = null

    private fun effectiveKey(): String =
        if (apiKey.isBlank() || apiKey in PLACEHOLDER_KEYS) BuildConfig.GEMINI_API_KEY else apiKey

    @Synchronized
    private fun getModel(): GenerativeModel {
        val key = effectiveKey()
        require(key.isNotBlank()) { "No Gemini API key configured" }
        if (cachedModel == null || cachedKey != key) {
            cachedModel = GenerativeModel(modelName = MODEL_NAME, apiKey = key)
            cachedKey = key
        }
        return cachedModel!!
    }

    fun updateApiKey(newKey: String) {
        if (newKey.isNotBlank()) apiKey = newKey
    }

    suspend fun validateApiKey(testKey: String): Boolean = withContext(Dispatchers.IO) {
        if (testKey.isBlank()) return@withContext false
        try {
            val response = GenerativeModel(modelName = MODEL_NAME, apiKey = testKey)
                .generateContent("Say 'ok'")
            response.text?.contains("ok", ignoreCase = true) ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    private fun cleanJson(text: String): String {
        val start = text.indexOf('[')
        val end = text.lastIndexOf(']')
        return if (start in 0 until end) text.substring(start, end + 1) else "[]"
    }

    /** Requests items from the model and parses them into [Vocad]s. */
    private suspend fun requestItems(prompt: String, projectId: Int): List<Vocad> {
        val response = getModel().generateContent(prompt)
        val array = JSONArray(cleanJson(response.text.orEmpty()))
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val word = obj.optString("word")
            val definition = obj.optString("definition")
            if (word.isBlank() || definition.isBlank()) null
            else Vocad(
                id = 0,
                projectId = projectId,
                word = word,
                definition = definition,
                example = obj.optString("example")
            )
        }
    }

    suspend fun generateVocabs(
        topic: String,
        projectId: Int,
        language: String,
        level: String
    ): List<Vocad> = withContext(Dispatchers.IO) {
        val prompt = "Act as a Google Learning Expert. Generate 10 vocabulary words about '$topic' " +
            "for '$level' difficulty. Primary language: '$language'. " +
            "Return raw JSON array: [{\"word\":\"...\", \"definition\":\"...\", \"example\":\"...\"}]"
        try {
            requestItems(prompt, projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fallback sample
            listOf(Vocad(0, projectId, "Welcome", "مرحباً", "Sample Word"))
        }
    }

    suspend fun generateQuestions(topic: String, count: Int): List<Vocad> = withContext(Dispatchers.IO) {
        val topicPrompt =
            if (topic.isBlank()) "random interesting trivia facts"
            else "trivia questions about '$topic'"
        val prompt = "Act as a Google Knowledge expert. Generate $count $topicPrompt. " +
            "Return raw JSON array: [{\"word\":\"Question?\", \"definition\":\"Correct Answer\", " +
            "\"example\":\"Additional interesting context/fact\"}]"
        try {
            requestItems(prompt, -1).ifEmpty { localTrivia.shuffled().take(count) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            localTrivia.shuffled().take(count)
        }
    }
}
