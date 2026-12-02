package com.example.vocards.ui

import com.example.vocards.data.Project
import com.example.vocards.data.Vocad
import com.example.vocards.data.VocadDao
import com.example.vocards.data.VocadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** In-memory DAO so the ViewModel can be tested without Room/Android. */
private class FakeVocadDao : VocadDao {
    val vocads = MutableStateFlow<List<Vocad>>(emptyList())
    val projects = MutableStateFlow<List<Project>>(emptyList())

    override fun getAllProjects(): Flow<List<Project>> = projects
    override suspend fun insertProject(project: Project): Long {
        val id = (projects.value.maxOfOrNull { it.id } ?: 0) + 1
        projects.value = projects.value + project.copy(id = id)
        return id.toLong()
    }
    override suspend fun updateProject(project: Project) {
        projects.value = projects.value.map { if (it.id == project.id) project else it }
    }
    override suspend fun deleteProject(project: Project) {
        projects.value = projects.value.filterNot { it.id == project.id }
    }
    override suspend fun getProjectById(id: Int): Project? = projects.value.find { it.id == id }
    override suspend fun swapProjectLanguages(id: Int) {
        projects.value = projects.value.map {
            if (it.id == id) it.copy(
                fromLanguage = it.toLanguage, toLanguage = it.fromLanguage,
                currentQuizMode = null, currentQuizWordIndex = 0, currentQuizWordIds = null
            ) else it
        }
    }
    override suspend fun swapVocadSides(projectId: Int) {
        vocads.value = vocads.value.map {
            if (it.projectId == projectId) it.copy(word = it.definition, definition = it.word) else it
        }
    }
    override fun getVocadsByProject(projectId: Int): Flow<List<Vocad>> =
        vocads.map { list -> list.filter { it.projectId == projectId } }
    override fun getAllVocads(): Flow<List<Vocad>> = vocads
    override suspend fun insertVocad(vocad: Vocad) {
        vocads.value = vocads.value + vocad.copy(id = (vocads.value.maxOfOrNull { it.id } ?: 0) + 1)
    }
    override suspend fun updateVocad(vocad: Vocad) {
        vocads.value = vocads.value.map { if (it.id == vocad.id) vocad else it }
    }
    override suspend fun deleteVocad(vocad: Vocad) {
        vocads.value = vocads.value.filterNot { it.id == vocad.id }
    }
    override suspend fun deleteSet(projectId: Int, setName: String) {
        vocads.value = vocads.value.filterNot { it.projectId == projectId && it.setName == setName }
    }
    override fun getVocadById(id: Int): Flow<Vocad> = vocads.map { list -> list.first { it.id == id } }
}

@OptIn(ExperimentalCoroutinesApi::class)
class QuizViewModelTest {

    private lateinit var dao: FakeVocadDao
    private lateinit var viewModel: QuizViewModel

    private val words = listOf(
        Vocad(id = 1, projectId = -1, word = "cat", definition = "a pet"),
        Vocad(id = 2, projectId = -1, word = "dog", definition = "a loyal pet"),
        Vocad(id = 3, projectId = -1, word = "bird", definition = "can fly"),
        Vocad(id = 4, projectId = -1, word = "fish", definition = "lives in water"),
        Vocad(id = 5, projectId = -1, word = "horse", definition = "can be ridden")
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        dao = FakeVocadDao().also { it.vocads.value = words }
        viewModel = QuizViewModel(VocadRepository(dao))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val state get() = viewModel.uiState.value

    @Test
    fun swapSides_flipsLanguagesAndWords_andTwiceRestores() = kotlinx.coroutines.test.runTest {
        val repo = VocadRepository(dao)
        val pid = repo.insertProject(Project(name = "de-ar", fromLanguage = "German", toLanguage = "Arabic")).toInt()
        repo.insertVocad(Vocad(projectId = pid, word = "Haus", definition = "بيت"))

        repo.swapSides(pid)
        val swapped = repo.getProjectById(pid)!!
        assertEquals("Arabic", swapped.fromLanguage)
        assertEquals("German", swapped.toLanguage)
        val v = dao.vocads.value.first { it.projectId == pid }
        assertEquals("بيت", v.word)
        assertEquals("Haus", v.definition)

        repo.swapSides(pid)
        assertEquals("German", repo.getProjectById(pid)!!.fromLanguage)
        assertEquals("Haus", dao.vocads.value.first { it.projectId == pid }.word)
    }

    @Test
    fun toggleDirection_swapsInQuiz_butSavesStoredCard() = kotlinx.coroutines.test.runTest {
        viewModel.startQuizDirect(QuizMode.WRITING, words)
        viewModel.toggleDirection()
        val first = state.vocads[0]
        assertEquals(words[0].definition, first.word)
        assertEquals(words[0].word, first.definition)
        assertTrue(state.reversed)

        viewModel.submitWritingAnswer(first.word)
        val stored = dao.vocads.value.first { it.id == first.id }
        assertEquals(words[0].word, stored.word)
        assertEquals(words[0].definition, stored.definition)
        assertEquals(1, stored.successCount)

        viewModel.toggleDirection()
        assertEquals(words[0].word, state.vocads[0].word)
    }

    @Test
    fun importSets_keepsEachFileAsItsOwnSet_inOneProject() = kotlinx.coroutines.test.runTest {
        val vm = VocadViewModel(VocadRepository(dao))
        val result = vm.importSets(
            items = listOf(
                VocadViewModel.ImportItem("Unit 1", "Haus - بيت\nBaum - شجرة"),
                VocadViewModel.ImportItem("Empty", "   "),
                VocadViewModel.ImportItem("Unit 2", "Hund - كلب")
            ),
            projectName = "Unit 1 +2 more", fromLang = "German", toLang = "Arabic", targetProjectId = null
        )
        assertEquals(3, result.words)
        assertEquals(listOf("Empty"), result.skipped)
        assertEquals(1, dao.projects.value.size)
        val pid = dao.projects.value.first().id
        val imported = dao.vocads.value.filter { it.projectId == pid }
        assertEquals(2, imported.count { it.setName == "Unit 1" })
        assertEquals(1, imported.count { it.setName == "Unit 2" })
    }

    @Test
    fun importSets_whenNothingUsable_createsNoProject() = kotlinx.coroutines.test.runTest {
        val vm = VocadViewModel(VocadRepository(dao))
        try {
            vm.importSets(listOf(VocadViewModel.ImportItem("A", " ")), "A", "English", "Arabic", null)
            org.junit.Assert.fail("expected an exception")
        } catch (e: IllegalStateException) {
            assertTrue(dao.projects.value.isEmpty())
        }
    }

    @Test
    fun startQuizDirect_withEmptyList_doesNothing() {
        viewModel.startQuizDirect(QuizMode.WRITING, emptyList())
        assertNull(state.currentMode)
    }

    @Test
    fun startQuizDirect_meaningMode_generatesFourOptionsIncludingAnswer() {
        viewModel.startQuizDirect(QuizMode.MEANING, words)
        assertEquals(4, state.options.size)
        assertTrue(words[0].definition in state.options)
        assertEquals(state.options.size, state.options.distinct().size)
    }

    @Test
    fun startQuizDirect_withTwoWords_generatesOnlyAvailableOptions() {
        viewModel.startQuizDirect(QuizMode.REVERSE, words.take(2))
        assertEquals(2, state.options.size)
        assertTrue(words[0].word in state.options)
    }

    @Test
    fun correctWritingAnswer_isCaseAndWhitespaceInsensitive() {
        viewModel.startQuizDirect(QuizMode.WRITING, words)
        viewModel.submitWritingAnswer("  CAT ")
        assertEquals(true, state.isAnswerCorrect)
        assertEquals(1, state.score)
        assertTrue(state.wrongAnswers.isEmpty())
    }

    @Test
    fun wrongWritingAnswer_recordsMistake() {
        viewModel.startQuizDirect(QuizMode.WRITING, words)
        viewModel.submitWritingAnswer("dog")
        assertEquals(false, state.isAnswerCorrect)
        assertEquals(0, state.score)
        assertEquals(listOf(words[0]), state.wrongAnswers)
        assertEquals(1, dao.vocads.value.first { it.id == 1 }.mistakeCount)
    }

    @Test
    fun submittingTwice_isIgnored() {
        viewModel.startQuizDirect(QuizMode.WRITING, words)
        viewModel.submitWritingAnswer("cat")
        viewModel.submitWritingAnswer("cat")
        viewModel.submitWritingAnswer("wrong")
        assertEquals(1, state.score)
        assertTrue(state.wrongAnswers.isEmpty())
        assertEquals(1, dao.vocads.value.first { it.id == 1 }.successCount)
        assertEquals(0, dao.vocads.value.first { it.id == 1 }.mistakeCount)
    }

    @Test
    fun choiceAnswer_meaningMode_comparesDefinition() {
        viewModel.startQuizDirect(QuizMode.MEANING, words)
        viewModel.submitChoiceAnswer(words[0].definition)
        assertEquals(true, state.isAnswerCorrect)
    }

    @Test
    fun choiceAnswer_reverseMode_comparesWord() {
        viewModel.startQuizDirect(QuizMode.REVERSE, words)
        viewModel.submitChoiceAnswer("dog")
        assertEquals(false, state.isAnswerCorrect)
        viewModel.nextQuestion()
        viewModel.submitChoiceAnswer("dog")
        assertEquals(true, state.isAnswerCorrect)
    }

    @Test
    fun submitWithoutActiveQuiz_doesNotCrash() {
        viewModel.submitWritingAnswer("anything")
        viewModel.submitChoiceAnswer("anything")
        viewModel.markAsLearned()
        assertEquals(0, state.score)
    }

    @Test
    fun nextQuestion_advancesAndResetsAnswerState() {
        viewModel.startQuizDirect(QuizMode.WRITING, words)
        viewModel.submitWritingAnswer("cat")
        viewModel.nextQuestion()
        assertEquals(1, state.currentIndex)
        assertNull(state.isAnswerCorrect)
        assertFalse(state.showResult)
    }

    @Test
    fun finishingLastQuestion_showsResult() {
        viewModel.startQuizDirect(QuizMode.WRITING, words.take(2))
        viewModel.submitWritingAnswer("cat")
        viewModel.nextQuestion()
        viewModel.submitWritingAnswer("dog")
        viewModel.nextQuestion()
        assertTrue(state.showResult)
        assertEquals(2, state.score)
    }

    @Test
    fun markAsLearned_updatesWordAndAdvances() {
        viewModel.startQuizDirect(QuizMode.FLASHCARDS, words)
        viewModel.markAsLearned()
        assertTrue(dao.vocads.value.first { it.id == 1 }.isLearned)
        assertEquals(1, state.currentIndex)
    }

    @Test
    fun resetQuiz_clearsState() {
        viewModel.startQuizDirect(QuizMode.WRITING, words)
        viewModel.resetQuiz()
        assertNull(state.currentMode)
        assertTrue(state.vocads.isEmpty())
    }

    @Test
    fun startQuiz_persistsSession_andFinishUpdatesStreak() {
        val projectId = kotlinx.coroutines.runBlocking {
            dao.insertProject(Project(name = "P")).toInt()
        }
        dao.vocads.value = words.take(2).map { it.copy(projectId = projectId) }

        viewModel.startQuiz(QuizMode.WRITING, projectId)
        val saved = kotlinx.coroutines.runBlocking { dao.getProjectById(projectId)!! }
        assertEquals("WRITING", saved.currentQuizMode)
        assertEquals(2, saved.currentQuizWordIds!!.split(",").size)

        repeat(2) {
            val word = state.vocads[state.currentIndex].word
            viewModel.submitWritingAnswer(word)
            viewModel.nextQuestion()
        }

        val finished = kotlinx.coroutines.runBlocking { dao.getProjectById(projectId)!! }
        assertNull(finished.currentQuizMode)
        assertNull(finished.currentQuizWordIds)
        assertEquals(1, finished.streak)
        assertTrue(finished.lastStudyDate > 0)
        assertTrue(state.showResult)
    }

    @Test
    fun startQuiz_onlyMistakes_filtersWords() {
        val projectId = kotlinx.coroutines.runBlocking {
            dao.insertProject(Project(name = "P")).toInt()
        }
        dao.vocads.value = listOf(
            words[0].copy(projectId = projectId, mistakeCount = 2),
            words[1].copy(projectId = projectId, mistakeCount = 0)
        )
        viewModel.startQuiz(QuizMode.WRITING, projectId, onlyMistakes = true)
        assertEquals(listOf(1), state.vocads.map { it.id })
    }
}
