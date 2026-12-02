package com.example.vocards

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import com.example.vocards.data.Project
import com.example.vocards.data.Vocad
import com.example.vocards.data.PopularLanguagesList
import com.example.vocards.ui.*
import com.example.vocards.ui.theme.*
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    private lateinit var ttsManager: TtsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        ttsManager = TtsManager(this)
        ttsManager.onVoiceUnavailable = { lang ->
            runOnUiThread {
                android.widget.Toast.makeText(
                    this,
                    "No $lang voice installed. Add it in Settings > Text-to-speech output.",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val application = context.applicationContext as VocadsApplication
            val factory = VocadViewModelFactory(application.repository, application.userPreferences)
            
            val vocadViewModel: VocadViewModel = viewModel(factory = factory)
            val quizViewModel: QuizViewModel = viewModel(factory = factory)
            val profileViewModel: ProfileViewModel = viewModel(factory = factory)
            
            val lang by profileViewModel.appLanguage.collectAsState()
            val isDarkModePref by profileViewModel.darkMode.collectAsState()
            
            // Dark Mode persistence logic
            val darkTheme = isDarkModePref ?: true

            LaunchedEffect(lang) { ttsManager.setLanguage(lang) }

            val currentUser = try {
                FirebaseAuth.getInstance().currentUser
            } catch (e: Exception) { null }
            val startDestination = if (currentUser == null || !currentUser.isEmailVerified) "welcome" else "projects"

            VocadsTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                Box(Modifier.fillMaxSize().background(QuizeeDarkBg), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.fillMaxHeight().widthIn(max = 640.dp)) {
                NavHost(navController = navController, startDestination = startDestination) {
                    composable("welcome") {
                        WelcomeScreen(onContinue = { email ->
                            profileViewModel.saveEmail(email)
                            profileViewModel.completeWelcome()
                            navController.navigate("projects") { popUpTo("welcome") { inclusive = true } } 
                        })
                    }
                    composable("projects") {
                        ProjectListScreen(
                            viewModel = vocadViewModel,
                            profileViewModel = profileViewModel,
                            quizViewModel = quizViewModel,
                            navController = navController,
                            onProjectClick = { id -> vocadViewModel.selectProject(id); navController.navigate("vocads") },
                            onProfileClick = { navController.navigate("profile") },
                            onStartQuiz = { mode, id, limit, mistakes, resume -> 
                                quizViewModel.startQuiz(mode, id, limit, mistakes, resume)
                                navController.navigate("quiz") 
                            }
                        )
                    }
                    composable("vocads") {
                        VocadApp(
                            viewModel = vocadViewModel,
                            profileViewModel = profileViewModel,
                            onStartQuiz = { mode, id, limit, mistakes, resume -> 
                                quizViewModel.startQuiz(mode, id, limit, mistakes, resume, vocadViewModel.selectedSet.value)
                                navController.navigate("quiz") 
                            },
                            onSpeak = { ttsManager.speak(it) },
                            onBack = { navController.popBackStack() },
                            onNavigateToProfile = { navController.navigate("profile") }
                        )
                    }
                    composable("quiz") {
                        QuizScreen(
                            viewModel = quizViewModel,
                            onNavigateBack = { quizViewModel.resetQuiz(); navController.popBackStack() },
                            onSpeakIn = { text, lang -> ttsManager.speak(text, lang) }
                        )
                    }
                    composable("voice_correction") {
                        VoiceCorrectionScreen(
                            viewModel = vocadViewModel,
                            onSpeak = { text, lang -> ttsManager.speak(text, lang) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("passive_listening") {
                        PassiveListeningScreen(
                            viewModel = vocadViewModel,
                            onSpeakAndWait = { text, lang -> ttsManager.speakAndAwait(text, lang) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("lock_screen_preview") {
                        LockScreenGlanceScreen(
                            viewModel = vocadViewModel,
                            onSpeak = { text, lang -> ttsManager.speak(text, lang) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("profile") {
                        ProfileScreen(
                            viewModel = profileViewModel, 
                            mainViewModel = vocadViewModel,
                            onBack = { navController.popBackStack() },
                            onSignOut = {
                                navController.navigate("welcome") { popUpTo(0) { inclusive = true } }
                            }
                        )
                    }
                }
                }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        ttsManager.shutDown()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    viewModel: VocadViewModel, 
    profileViewModel: ProfileViewModel,
    quizViewModel: QuizViewModel,
    navController: NavHostController,
    onProjectClick: (Int) -> Unit, 
    onProfileClick: () -> Unit,
    onStartQuiz: (QuizMode, Int, Int?, Boolean, Boolean) -> Unit
) {
    val projects by viewModel.projectsState.collectAsState()
    val allVocads by viewModel.allVocadsState.collectAsState()
    val userEmail by profileViewModel.userEmail.collectAsState()
    val defaultFrom by profileViewModel.defaultFromLanguage.collectAsState()
    val defaultTo by profileViewModel.defaultToLanguage.collectAsState()
    val context = LocalContext.current
    
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var projectToDelete by remember { mutableStateOf<Project?>(null) }
    var currentTab by remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current

    val dailyMissionWords = remember(projects.size) { 
        if (allVocads.isNotEmpty()) allVocads.shuffled().take(3).map { it.word } else emptyList()
    }

    val filteredProjects = if (searchQuery.isBlank()) projects else projects.filter { project ->
        val projectWords = allVocads.filter { it.projectId == project.id }
        project.name.contains(searchQuery, ignoreCase = true) || 
        projectWords.any { it.word.contains(searchQuery, ignoreCase = true) }
    }

    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = QuizeeDarkBg,
        bottomBar = {
            NavigationBar(containerColor = QuizeeCardBg, contentColor = Color.White) {
                NavigationBarItem(selected = currentTab == 0, onClick = { currentTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                NavigationBarItem(selected = false, onClick = { showAddDialog = true }, icon = { Icon(Icons.Default.Add, null) }, label = { Text("Create") })
                NavigationBarItem(selected = currentTab == 1, onClick = { currentTab = 1 }, icon = { Icon(Icons.Default.Folder, null) }, label = { Text("Library") })
                NavigationBarItem(selected = false, onClick = onProfileClick, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Settings") })
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                Spacer(Modifier.height(48.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(modifier = Modifier.weight(1f).height(50.dp), shape = CircleShape, color = QuizeeCardBg) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                            Icon(Icons.Default.Search, null, tint = QuizeeSecondaryText)
                            Spacer(Modifier.width(12.dp))
                            BasicTextField(
                                value = searchQuery, onValueChange = { searchQuery = it },
                                textStyle = LocalTextStyle.current.copy(color = Color.White),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier.weight(1f),
                                decorationBox = { if (searchQuery.isEmpty()) Text("Search missions...", color = QuizeeSecondaryText); it() }
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Surface(modifier = Modifier.size(50.dp), shape = CircleShape, color = QuizeeAccent, onClick = onProfileClick) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(userEmail?.take(1)?.uppercase() ?: "U", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        }
                    }
                }
            }

            if (currentTab == 0) {
                item {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Recents", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        IconButton(onClick = { showImportDialog = true }) { Icon(Icons.Default.FileUpload, null, tint = QuizeeAccent) }
                    }
                }
                if (filteredProjects.isEmpty()) { item { Text("No missions yet.", color = QuizeeSecondaryText) } } 
                else { items(filteredProjects.take(5)) { RecentsItem(it, onDelete = { projectToDelete = it }, onClick = { onProjectClick(it.id) }) } }

                item {
                    Text("Dictionary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    DictionaryCard(defaultFrom, defaultTo)
                }

                item { Text("For your next study session", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        item {
                            StudyToolCard("Daily Challenge", Icons.Default.EmojiEvents, QuizeeAccent) {
                                if (projects.isNotEmpty()) {
                                    onStartQuiz(QuizMode.MEANING, projects.random().id, 5, false, false)
                                } else { showAddDialog = true }
                            }
                        }
                        item { StudyToolCard("Voice Check", Icons.Default.Mic, QuizeeToolSky) { navController.navigate("voice_correction") } }
                        item { StudyToolCard("Passive", Icons.Default.Headset, QuizeeToolBlue) { navController.navigate("passive_listening") } }
                        item { StudyToolCard("Glance", Icons.Default.PhonelinkLock, QuizeeToolLight) { navController.navigate("lock_screen_preview") } }
                    }
                }
            } else {
                item { Text("Library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White) }
                items(filteredProjects) { RecentsItem(it, onDelete = { projectToDelete = it }, onClick = { onProjectClick(it.id) }) }
            }
        }

        if (showAddDialog) AddProjectDialog(onDismiss = { showAddDialog = false }, defaultFrom = defaultFrom, defaultTo = defaultTo, onConfirm = { n, d, f, t -> viewModel.addProject(n, d, f, t); showAddDialog = false })
        if (showImportDialog) {
            ImportDialog(
                viewModel = viewModel,
                targetProjectId = null,
                defaultFrom = defaultFrom,
                defaultTo = defaultTo,
                onDismiss = { showImportDialog = false },
                onImported = { count, skipped ->
                    showImportDialog = false
                    android.widget.Toast.makeText(context, importMessage("Imported", count, skipped), android.widget.Toast.LENGTH_LONG).show()
                }
            )
        }
        if (projectToDelete != null) {
            AlertDialog(onDismissRequest = { projectToDelete = null }, title = { Text("Delete?") }, text = { Text("Delete '${projectToDelete?.name}'?") }, 
                confirmButton = { Button(onClick = { projectToDelete?.let { viewModel.deleteProject(it) }; projectToDelete = null }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("Delete") } },
                dismissButton = { TextButton(onClick = { projectToDelete = null }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
fun RecentsItem(project: Project, onDelete: () -> Unit, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onClick() }, verticalAlignment = Alignment.CenterVertically) {
        Surface(modifier = Modifier.size(60.dp), shape = RoundedCornerShape(12.dp), color = QuizeeCardBg) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Style, null, tint = QuizeeAccent, modifier = Modifier.size(28.dp)) }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(project.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("${project.fromLanguage} \u2192 ${project.toLanguage}", color = QuizeeSecondaryText, fontSize = 12.sp)
        }
        IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = Color.Red.copy(alpha = 0.6f)) }
    }
}

@Composable
fun FeaturedMissionCard(title: String, subtitle: String, buttonText: String, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = QuizeeCardBg), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))) {
        Column(Modifier.padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Icon(Icons.Default.AutoAwesome, null, tint = QuizeeAccent, modifier = Modifier.size(48.dp)); Icon(Icons.Default.MoreVert, null, tint = Color.White) }
            Spacer(Modifier.height(16.dp))
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, color = QuizeeSecondaryText, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = QuizeeAccent)) { Text(buttonText, color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun StudyToolCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.width(160.dp).height(120.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = QuizeeCardBg)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(32.dp), tint = color)
            Spacer(Modifier.height(12.dp))
            Text(title, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocadApp(viewModel: VocadViewModel, profileViewModel: ProfileViewModel, onStartQuiz: (QuizMode, Int, Int?, Boolean, Boolean) -> Unit, onSpeak: (String) -> Unit, onBack: () -> Unit, onNavigateToProfile: () -> Unit) {
    val vocads by viewModel.currentVocadsState.collectAsState()
    val projects by viewModel.projectsState.collectAsState()
    val projectId by viewModel.selectedProjectId.collectAsState()
    var showImportDialog by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val currentProject = projects.find { it.id == projectId }
    val selectedSet by viewModel.selectedSet.collectAsState()
    val allVocads by viewModel.allVocadsState.collectAsState()
    val allProjectVocads = remember(allVocads, projectId) { allVocads.filter { it.projectId == projectId } }
    val setNames = remember(allProjectVocads) { allProjectVocads.mapNotNull { it.setName }.distinct().sorted() }
    var setToDelete by remember { mutableStateOf<String?>(null) }

    Scaffold(containerColor = QuizeeDarkBg, topBar = { TopAppBar(title = { Text(currentProject?.name ?: "", color = Color.White) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) } }, actions = { IconButton(onClick = { projectId?.let { viewModel.swapSides(it) } }) { Icon(Icons.Default.SwapHoriz, "Swap sides", tint = Color.White) }; IconButton(onClick = { showImportDialog = true }) { Icon(Icons.Default.FileUpload, null, tint = Color.White) }; IconButton(onClick = { showSplitDialog = true }) { Icon(Icons.Default.Layers, null, tint = Color.White) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) }) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                val pagerState = rememberPagerState(pageCount = { vocads.size.coerceAtLeast(1) })
                Card(modifier = Modifier.fillMaxWidth().height(240.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = QuizeeCardBg)) {
                    Box(Modifier.fillMaxSize()) {
                        HorizontalPager(state = pagerState) { page ->
                            var isFlipped by remember(page) { mutableStateOf(false) }
                            Box(Modifier.fillMaxSize().clickable { isFlipped = !isFlipped }, contentAlignment = Alignment.Center) {
                                if (vocads.isEmpty()) { Text("No words", color = Color.White) } 
                                else { Text(if (isFlipped) vocads[page].definition else vocads[page].word, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                            }
                        }
                    }
                }
            }
            item {
                Column {
                    Text("${vocads.size} words", color = QuizeeSecondaryText, fontWeight = FontWeight.Medium)
                    currentProject?.let { Text("${it.fromLanguage} \u2192 ${it.toLanguage}", color = QuizeeSecondaryText, fontSize = 13.sp) }
                }
            }
            if (setNames.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedSet == null,
                                onClick = { viewModel.selectSet(null) },
                                label = { Text("All (${allProjectVocads.size})") }
                            )
                            setNames.forEach { name ->
                                FilterChip(
                                    selected = selectedSet == name,
                                    onClick = { viewModel.selectSet(name) },
                                    label = { Text("$name (${allProjectVocads.count { it.setName == name }})", maxLines = 1) },
                                    trailingIcon = if (selectedSet == name) {
                                        { Icon(Icons.Default.Close, "Remove set", Modifier.size(16.dp).clickable { setToDelete = name }) }
                                    } else null
                                )
                            }
                        }
                        Text("Each import is its own set. Pick one to study only that set.", color = QuizeeSecondaryText, fontSize = 12.sp)
                    }
                }
            }
            val id = projectId
            val modes = listOf(
                StudyModeInfo("Flashcards", "Flip and self-check", Icons.Default.Style, QuizMode.FLASHCARDS, QuizeeToolBlue),
                StudyModeInfo("Learn", "Adaptive practice", Icons.Default.Autorenew, QuizMode.LEARN, QuizeeToolSky),
                StudyModeInfo("Test", "Pick the meaning", Icons.Default.Description, QuizMode.MEANING, QuizeeToolLight),
                StudyModeInfo("Reverse test", "Pick the word", Icons.Default.SwapHoriz, QuizMode.REVERSE, QuizeeAccent),
                StudyModeInfo("Writing", "Type the answer", Icons.Default.Edit, QuizMode.WRITING, QuizeeToolSky),
                StudyModeInfo("Blocks", "Build the word", Icons.Default.GridView, QuizMode.BLOCKS, QuizeeToolBlue),
                StudyModeInfo("Match", "Pair words fast", Icons.Default.Extension, QuizMode.MATCH, QuizeeToolLight),
                StudyModeInfo("Blast", "Beat the clock", Icons.Default.RocketLaunch, QuizMode.BLAST, QuizeeAccent)
            )
            items(modes.chunked(2)) { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { m ->
                        ModeTile(
                            m, Modifier.weight(1f),
                            enabled = id != null && vocads.isNotEmpty()
                        ) { id?.let { onStartQuiz(m.mode, it, null, false, false) } }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
        if (showSplitDialog) { QuizSettingsDialog(title = "Split Mission", onDismiss = { showSplitDialog = false }, onStart = { limit, _ -> projectId?.let { onStartQuiz(QuizMode.LEARN, it, limit, false, false) }; showSplitDialog = false }) }
        setToDelete?.let { name ->
            AlertDialog(
                onDismissRequest = { setToDelete = null },
                title = { Text("Remove set?") },
                text = { Text("Remove '$name' and its ${allProjectVocads.count { it.setName == name }} words from this project? This can't be undone.") },
                confirmButton = {
                    Button(
                        onClick = { projectId?.let { viewModel.deleteSet(it, name) }; setToDelete = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                    ) { Text("Remove") }
                },
                dismissButton = { TextButton(onClick = { setToDelete = null }) { Text("Cancel") } }
            )
        }
        if (showImportDialog) {
            ImportDialog(
                viewModel = viewModel,
                targetProjectId = projectId,
                onDismiss = { showImportDialog = false },
                onImported = { count, skipped ->
                    showImportDialog = false
                    android.widget.Toast.makeText(context, importMessage("Added", count, skipped), android.widget.Toast.LENGTH_LONG).show()
                }
            )
        }
    }
}

/**
 * Home-screen word lookup between two languages, starting from the user's default study languages.
 * Translation runs on the device; language packs are downloaded once.
 */
@Composable
fun DictionaryCard(defaultFrom: String, defaultTo: String) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<DictionaryResult?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var fromLang by remember(defaultFrom) { mutableStateOf(defaultFrom) }
    var toLang by remember(defaultTo) { mutableStateOf(defaultTo) }

    fun lookUp() {
        val word = query.trim()
        if (word.isEmpty() || loading) return
        focusManager.clearFocus()
        loading = true
        result = null
        message = null
        scope.launch {
            try {
                when (val outcome = lookUpWord(word, fromLang, toLang) { message = it }) {
                    is LookupOutcome.Found -> { result = outcome.result; message = null }
                    is LookupOutcome.Failed -> message = outcome.message
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                message = "Offline translation isn't available right now."
            }
            loading = false
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = QuizeeCardBg)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MenuBook, null, tint = QuizeeAccent)
                Spacer(Modifier.width(12.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it; if (it.isBlank()) { result = null; message = null } },
                    textStyle = LocalTextStyle.current.copy(color = Color.White),
                    singleLine = true,
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(QuizeeAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { lookUp() }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { if (query.isEmpty()) Text("Look up a word...", color = QuizeeSecondaryText); it() }
                )
                if (loading) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = QuizeeAccent, strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = { lookUp() }, enabled = query.isNotBlank()) {
                        Icon(Icons.Default.Search, "Look up", tint = if (query.isNotBlank()) QuizeeAccent else QuizeeSecondaryText)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageDropdown("From", fromLang, { fromLang = it; result = null }, Modifier.weight(1f))
                IconButton(onClick = { val t = fromLang; fromLang = toLang; toLang = t; result = null }) {
                    Icon(Icons.Default.SwapHoriz, "Swap languages", tint = QuizeeAccent)
                }
                LanguageDropdown("To", toLang, { toLang = it; result = null }, Modifier.weight(1f))
            }
            result?.let { r ->
                Text(r.word, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                r.translation?.let { Text(it, color = QuizeeAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                r.definition?.let { Text(it, color = Color.White.copy(alpha = 0.85f)) }
                r.example?.let { Text("\"$it\"", color = QuizeeSecondaryText, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic) }
                Text("Translated on your device. Single words can be inaccurate.", color = QuizeeSecondaryText, fontSize = 11.sp)
            }
            message?.let { Text(it, color = QuizeeSecondaryText, fontSize = 13.sp) }
            if (loading && message?.startsWith("Downloading") == true) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = QuizeeAccent, trackColor = QuizeeButtonBg)
            }
        }
    }
}

/** "Added 12 words" or, when some files had nothing usable, "Added 12 words. Skipped: a.txt, b.pdf". */
fun importMessage(verb: String, count: Int, skipped: List<String>): String {
    val base = "$verb $count words"
    return if (skipped.isEmpty()) base else "$base. Skipped: ${skipped.joinToString(", ")}"
}

data class StudyModeInfo(
    val title: String,
    val hint: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val mode: QuizMode,
    val color: Color
)

/** A study mode as a tile: tinted card, round icon badge, title and a one-line hint. */
@Composable
fun ModeTile(info: StudyModeInfo, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val tint = if (enabled) info.color else QuizeeSecondaryText
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(120.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = tint.copy(alpha = 0.14f),
            disabledContainerColor = QuizeeCardBg.copy(alpha = 0.5f)
        )
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Surface(shape = CircleShape, color = tint.copy(alpha = 0.28f), modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(info.icon, null, tint = tint, modifier = Modifier.size(24.dp))
                }
            }
            Column {
                Text(info.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                Text(info.hint, color = QuizeeSecondaryText, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun ModeRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(64.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = QuizeeCardBg, disabledContainerColor = QuizeeCardBg.copy(alpha = 0.5f))
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (enabled) tint else QuizeeSecondaryText, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(20.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}

@Composable
fun ActionItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = QuizeeCardBg)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = QuizeeAccent, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(16.dp)); Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    }
}

@Composable
fun AddProjectDialog(onDismiss: () -> Unit, defaultFrom: String = "English", defaultTo: String = "Arabic", onConfirm: (String, String?, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var fromLang by remember { mutableStateOf(defaultFrom) }
    var toLang by remember { mutableStateOf(defaultTo) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = QuizeeCardBg,
        title = { Text("New Collection", color = Color.White) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LanguageDropdown("From", fromLang, { fromLang = it }, Modifier.weight(1f))
                    IconButton(onClick = { val t = fromLang; fromLang = toLang; toLang = t }) {
                        Icon(Icons.AutoMirrored.Filled.CompareArrows, "Swap languages", tint = QuizeeAccent)
                    }
                    LanguageDropdown("To", toLang, { toLang = it }, Modifier.weight(1f))
                }
            }
        },
        confirmButton = { Button(onClick = { if (name.isNotBlank()) onConfirm(name, desc, fromLang, toLang) }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun QuizSettingsDialog(title: String, onDismiss: () -> Unit, onStart: (Int?, Boolean) -> Unit) {
    var limit by remember { mutableStateOf("10") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(value = limit, onValueChange = { limit = it }, label = { Text("Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) }, confirmButton = { Button(onClick = { onStart(limit.toIntOrNull(), false) }) { Text("Start") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun AddVocadDialog(onDismiss: () -> Unit, onConfirm: (String, String, String?) -> Unit) {
    var w by remember { mutableStateOf("") }
    var d by remember { mutableStateOf("") }
    var e by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add Word") }, text = { Column { OutlinedTextField(value = w, onValueChange = { w = it }, label = { Text("Word") }); OutlinedTextField(value = d, onValueChange = { d = it }, label = { Text("Definition") }); OutlinedTextField(value = e, onValueChange = { e = it }, label = { Text("Example") }) } }, confirmButton = { Button(onClick = { if (w.isNotBlank() && d.isNotBlank()) onConfirm(w, d, e.ifBlank { null }) }) { Text("Add") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

suspend fun fetchDefinition(word: String): Pair<String, String?>? = withContext(Dispatchers.IO) {
    val trimmed = word.trim()
    if (trimmed.isEmpty()) return@withContext null
    var conn: HttpURLConnection? = null
    try {
        val encoded = java.net.URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
        conn = (URL("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        if (conn.responseCode != 200) return@withContext null
        val res = conn.inputStream.bufferedReader().use { it.readText() }
        val def = JSONArray(res).optJSONObject(0)
            ?.optJSONArray("meanings")?.optJSONObject(0)
            ?.optJSONArray("definitions")?.optJSONObject(0)
            ?: return@withContext null
        val definition = def.optString("definition").ifBlank { return@withContext null }
        Pair(definition, def.optString("example").ifBlank { null })
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}
