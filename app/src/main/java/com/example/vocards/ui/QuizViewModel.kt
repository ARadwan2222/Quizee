package com.example.vocards.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vocards.data.StreakCalculator
import com.example.vocards.data.Vocad
import com.example.vocards.data.VocadRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class QuizMode {
    FLASHCARDS, WRITING, MEANING, REVERSE, LEARN, BLOCKS, MATCH, BLAST
}

data class QuizUiState(
    val projectId: Int? = null,
    val wordLanguage: String? = null,
    val definitionLanguage: String? = null,
    val reversed: Boolean = false,
    val currentMode: QuizMode? = null,
    val vocads: List<Vocad> = emptyList(),
    val currentIndex: Int = 0,
    val options: List<String> = emptyList(),
    val isAnswerCorrect: Boolean? = null,
    val showResult: Boolean = false,
    val score: Int = 0,
    val wrongAnswers: List<Vocad> = emptyList()
)

class QuizViewModel(private val repository: VocadRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    fun startQuizDirect(mode: QuizMode, vocads: List<Vocad>) {
        if (vocads.isNotEmpty()) {
            _uiState.update { 
                QuizUiState(
                    projectId = -1,
                    currentMode = mode,
                    vocads = vocads,
                    currentIndex = 0,
                    score = 0,
                    showResult = false
                )
            }
            if (mode == QuizMode.MEANING || mode == QuizMode.REVERSE) generateOptions()
        }
    }

    fun startQuiz(mode: QuizMode, projectId: Int, limit: Int? = null, onlyMistakes: Boolean = false, resume: Boolean = false, setName: String? = null) {
        viewModelScope.launch {
            val project = repository.getProjectById(projectId) ?: return@launch
            
            if (resume && project.currentQuizMode != null && project.currentQuizMode == mode.name) {
                // Restore session
                val allVocads = repository.getVocadsByProjectStream(projectId).first()
                val idList = project.currentQuizWordIds?.split(",")?.mapNotNull { it.toIntOrNull() } ?: emptyList()
                val sessionVocads = idList.mapNotNull { id -> allVocads.find { it.id == id } }
                
                if (sessionVocads.isNotEmpty()) {
                    _uiState.update { 
                        QuizUiState(
                            projectId = projectId,
                            wordLanguage = project.fromLanguage,
                            definitionLanguage = project.toLanguage,
                            currentMode = mode,
                            vocads = sessionVocads,
                            currentIndex = project.currentQuizWordIndex,
                            showResult = false
                        )
                    }
                    if (mode == QuizMode.MEANING || mode == QuizMode.REVERSE) generateOptions()
                    return@launch
                }
            }

            // Start new session
            var projectVocads = repository.getVocadsByProjectStream(projectId).first().shuffled()
            if (setName != null) projectVocads = projectVocads.filter { it.setName == setName }
            if (onlyMistakes) projectVocads = projectVocads.filter { it.mistakeCount > 0 }
            val finalVocads = if (limit != null && limit > 0) projectVocads.take(limit) else projectVocads

            if (finalVocads.isNotEmpty()) {
                val vocadIds = finalVocads.joinToString(",") { it.id.toString() }
                repository.updateProject(project.copy(
                    currentQuizMode = mode.name,
                    currentQuizWordIndex = 0,
                    currentQuizWordIds = vocadIds
                ))

                _uiState.update { 
                    QuizUiState(
                        projectId = projectId,
                        wordLanguage = project.fromLanguage,
                        definitionLanguage = project.toLanguage,
                        currentMode = mode,
                        vocads = finalVocads,
                        currentIndex = 0,
                        score = 0,
                        showResult = false
                    )
                }
                if (mode == QuizMode.MEANING || mode == QuizMode.REVERSE) generateOptions()
            }
        }
    }

    private fun Vocad.flipped() = copy(word = definition, definition = word)

    /** The stored version of a card: undoes the in-quiz direction swap before anything is saved. */
    private fun Vocad.asStored() = if (_uiState.value.reversed) flipped() else this

    /** Switches the learning direction for this quiz only; the saved set is not changed. */
    fun toggleDirection() {
        _uiState.update {
            it.copy(
                reversed = !it.reversed,
                vocads = it.vocads.map { v -> v.flipped() },
                wrongAnswers = it.wrongAnswers.map { v -> v.flipped() },
                wordLanguage = it.definitionLanguage,
                definitionLanguage = it.wordLanguage
            )
        }
        generateOptions()
    }

    private fun generateOptions() {
        val currentState = _uiState.value
        val currentVocad = currentState.vocads.getOrNull(currentState.currentIndex) ?: return
        
        if (currentState.currentMode == QuizMode.MEANING) {
            val otherMeanings = currentState.vocads
                .filter { it.id != currentVocad.id }
                .map { it.definition }
                .distinct()
                .shuffled()
                .take(3)
            val options = (otherMeanings + currentVocad.definition).shuffled()
            _uiState.update { it.copy(options = options, isAnswerCorrect = null) }
        } else if (currentState.currentMode == QuizMode.REVERSE) {
            val otherWords = currentState.vocads
                .filter { it.id != currentVocad.id }
                .map { it.word }
                .distinct()
                .shuffled()
                .take(3)
            val options = (otherWords + currentVocad.word).shuffled()
            _uiState.update { it.copy(options = options, isAnswerCorrect = null) }
        }
    }

    fun submitWritingAnswer(answer: String) {
        val state = _uiState.value
        val vocad = state.vocads.getOrNull(state.currentIndex) ?: return
        recordAnswer(vocad, answer.trim().equals(vocad.word.trim(), ignoreCase = true))
    }

    fun submitChoiceAnswer(selected: String) {
        val state = _uiState.value
        val vocad = state.vocads.getOrNull(state.currentIndex) ?: return
        val isCorrect = if (state.currentMode == QuizMode.MEANING) {
            selected == vocad.definition
        } else {
            selected == vocad.word
        }
        recordAnswer(vocad, isCorrect)
    }

    private fun recordAnswer(vocad: Vocad, isCorrect: Boolean) {
        // Ignore repeated taps once this question has been answered
        if (_uiState.value.isAnswerCorrect != null) return
        updateWordStats(vocad, isCorrect)
        _uiState.update {
            it.copy(
                isAnswerCorrect = isCorrect,
                score = if (isCorrect) it.score + 1 else it.score,
                wrongAnswers = if (isCorrect) it.wrongAnswers else it.wrongAnswers + vocad
            )
        }
    }

    private fun updateWordStats(vocad: Vocad, isCorrect: Boolean) {
        val stored = vocad.asStored()
        viewModelScope.launch {
            val updated = if (isCorrect) {
                stored.copy(successCount = stored.successCount + 1, lastReviewed = System.currentTimeMillis())
            } else {
                stored.copy(mistakeCount = stored.mistakeCount + 1, lastReviewed = System.currentTimeMillis())
            }
            repository.updateVocad(updated)
        }
    }

    fun nextQuestion() {
        val currentState = _uiState.value
        val nextIndex = currentState.currentIndex + 1
        val projectId = currentState.projectId?.takeIf { it > 0 }

        if (nextIndex < currentState.vocads.size) {
            // Quiz continues: persist progress so the session can be resumed
            if (projectId != null) {
                viewModelScope.launch {
                    repository.getProjectById(projectId)?.let { project ->
                        repository.updateProject(project.copy(currentQuizWordIndex = nextIndex))
                    }
                }
            }
            _uiState.update { it.copy(
                currentIndex = nextIndex,
                isAnswerCorrect = null
            ) }
            if (currentState.currentMode == QuizMode.MEANING || currentState.currentMode == QuizMode.REVERSE) {
                generateOptions()
            }
        } else {
            // Quiz finished: clear the saved session and update the streak in a single write
            if (projectId != null) {
                viewModelScope.launch {
                    repository.getProjectById(projectId)?.let { project ->
                        repository.updateProject(project.copy(
                            currentQuizMode = null,
                            currentQuizWordIndex = 0,
                            currentQuizWordIds = null,
                            streak = StreakCalculator.calculate(project.lastStudyDate, project.streak),
                            lastStudyDate = System.currentTimeMillis()
                        ))
                    }
                }
            }
            _uiState.update { it.copy(showResult = true) }
        }
    }

    fun markAsLearned() {
        val currentState = _uiState.value
        val currentVocad = currentState.vocads.getOrNull(currentState.currentIndex)?.asStored() ?: return
        viewModelScope.launch {
            repository.updateVocad(currentVocad.copy(isLearned = true))
        }
        nextQuestion()
    }
    
    fun resetQuiz() {
        _uiState.value = QuizUiState()
    }
}
