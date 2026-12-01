package com.example.vocards.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vocards.data.Project
import com.example.vocards.data.Vocad
import com.example.vocards.data.VocabImportParser
import com.example.vocards.data.VocadRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class VocadViewModel(
    private val repository: VocadRepository
) : ViewModel() {

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating = _isGenerating.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedProjectId = MutableStateFlow<Int?>(null)
    val selectedProjectId = _selectedProjectId.asStateFlow()

    val projectsState: StateFlow<List<Project>> =
        repository.getAllProjectsStream()
            .map { list -> list.sortedBy { it.name } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val allVocadsState: StateFlow<List<Vocad>> =
        repository.getAllVocadsStream()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentVocadsState: StateFlow<List<Vocad>> =
        _selectedProjectId.flatMapLatest { projectId ->
            if (projectId == null) flowOf(emptyList())
            else combine(repository.getVocadsByProjectStream(projectId), _searchQuery) { vocads, query ->
                if (query.isBlank()) vocads
                else vocads.filter { 
                    it.word.contains(query, ignoreCase = true) || 
                    it.definition.contains(query, ignoreCase = true) 
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val projectProgress: StateFlow<Map<Int, Float>> =
        repository.getAllProjectsStream().flatMapLatest { projects ->
            val flows = projects.map { project ->
                repository.getVocadsByProjectStream(project.id).map { vocads ->
                    project.id to if (vocads.isEmpty()) 0f else vocads.count { it.isLearned }.toFloat() / vocads.size
                }
            }
            if (flows.isEmpty()) flowOf(emptyMap())
            else combine(flows) { it.toMap() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun selectProject(projectId: Int?) {
        _selectedProjectId.value = projectId
    }

    fun addProject(name: String, description: String? = null, fromLang: String = "English", toLang: String = "Arabic") {
        viewModelScope.launch {
            repository.insertProject(Project(name = name, description = description, fromLanguage = fromLang, toLanguage = toLang))
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            repository.deleteProject(project)
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun addVocad(word: String, definition: String, example: String?) {
        val projectId = _selectedProjectId.value ?: return
        viewModelScope.launch {
            repository.insertVocad(Vocad(projectId = projectId, word = word, definition = definition, example = example))
        }
    }

    fun deleteVocad(vocad: Vocad) {
        viewModelScope.launch {
            repository.deleteVocad(vocad)
        }
    }

    /**
     * Imports [rawText] into [targetProjectId], or into a new project called [projectName] when it is null.
     * Returns the number of imported words; throws if nothing could be imported.
     */
    suspend fun importText(
        rawText: String,
        projectName: String,
        fromLang: String,
        toLang: String,
        targetProjectId: Int?
    ): Int {
        val words = VocabImportParser.parse(rawText, targetProjectId ?: 0)
        if (words.isEmpty()) throw IllegalStateException("No words found")
        val id = targetProjectId
            ?: repository.insertProject(Project(name = projectName, fromLanguage = fromLang, toLanguage = toLang)).toInt()
        words.forEach { repository.insertVocad(it.copy(projectId = id)) }
        return words.size
    }

    /** Downloads [url] (https only) and imports it like [importText]. */
    suspend fun importUrl(
        url: String,
        projectName: String,
        fromLang: String,
        toLang: String,
        targetProjectId: Int?
    ): Int {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) throw IllegalArgumentException("Only https:// links are supported")
        val content = withContext(Dispatchers.IO) { downloadText(trimmed) }
        return importText(content, projectName, fromLang, toLang, targetProjectId)
    }

    private fun downloadText(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(8 * 1024)
                val sb = StringBuilder()
                while (true) {
                    val n = reader.read(buffer)
                    if (n < 0) break
                    sb.append(buffer, 0, n)
                    if (sb.length > MAX_IMPORT_CHARS) throw IllegalStateException("Import too large")
                }
                return sb.toString()
            }
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val MAX_IMPORT_CHARS = 2_000_000
    }
}
