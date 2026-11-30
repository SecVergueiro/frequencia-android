package app.frequencia.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.frequencia.tracker.data.preferences.ThemeChoice
import app.frequencia.tracker.data.repository.AcademicRepository
import app.frequencia.tracker.notifications.ReminderScheduler
import app.frequencia.tracker.ui.AppViewModel
import app.frequencia.tracker.ui.PendingScreen
import app.frequencia.tracker.ui.SettingsScreen
import app.frequencia.tracker.ui.SetupScreen
import app.frequencia.tracker.ui.SubjectHistoryScreen
import app.frequencia.tracker.ui.SubjectsScreen
import app.frequencia.tracker.ui.UiState
import app.frequencia.tracker.ui.theme.FrequenciaTheme
import java.time.LocalTime
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as FrequenciaApplication).container
        setContent {
            val themeChoice by container.preferencesRepository.themeChoice
                .collectAsStateWithLifecycle(initialValue = ThemeChoice.SYSTEM)
            val primaryReminderTime by container.preferencesRepository.primaryReminderTime
                .collectAsStateWithLifecycle(initialValue = LocalTime.of(8, 0))
            val secondaryReminderTime by container.preferencesRepository.secondaryReminderTime
                .collectAsStateWithLifecycle(initialValue = LocalTime.of(20, 0))
            val scope = rememberCoroutineScope()

            FrequenciaTheme(themeChoice) {
                FrequenciaApp(
                    repository = container.academicRepository,
                    themeChoice = themeChoice,
                    onThemeChange = { scope.launch { container.preferencesRepository.setThemeChoice(it) } },
                    primaryReminderTime = primaryReminderTime,
                    secondaryReminderTime = secondaryReminderTime,
                    onSaveReminderTimes = { primary, secondary ->
                        scope.launch {
                            container.preferencesRepository.setReminderTimes(primary, secondary)
                            // REPLACE, ao contrário do agendamento inicial: uma mudança explícita de
                            // horário precisa valer a partir de agora, não só a partir de amanhã.
                            ReminderScheduler.scheduleDaily(
                                context = this@MainActivity,
                                primaryTime = primary,
                                repeatTime = secondary,
                                replace = true,
                            )
                        }
                    },
                )
            }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    RESPONDER("Responder", Icons.Filled.CheckCircle),
    FALTAS("Faltas", Icons.AutoMirrored.Filled.List),
    CONFIGURACOES("Ajustes", Icons.Filled.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrequenciaApp(
    repository: AcademicRepository,
    themeChoice: ThemeChoice,
    onThemeChange: (ThemeChoice) -> Unit,
    primaryReminderTime: LocalTime,
    secondaryReminderTime: LocalTime,
    onSaveReminderTimes: (LocalTime, LocalTime) -> Unit,
) {
    val viewModel: AppViewModel = viewModel(factory = AppViewModel.Factory(repository))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var tab by rememberSaveable { mutableStateOf(Tab.RESPONDER) }
    // O histórico de uma disciplina é um detalhe empilhado sobre a aba Faltas, não uma quarta aba.
    var openSubjectId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    BackHandler(enabled = openSubjectId != null) { openSubjectId = null }

    val ready = state as? UiState.Ready
    val openStatus = openSubjectId?.let { ready?.statusFor(it) }
    // Se a disciplina aberta sumir da configuração, volta para a lista em vez de mostrar vazio.
    if (openSubjectId != null && ready != null && openStatus == null) openSubjectId = null

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (ready == null) return@Scaffold
            if (openStatus != null) {
                TopAppBar(
                    title = { Text(openStatus.subject.name) },
                    navigationIcon = {
                        IconButton(onClick = { openSubjectId = null }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                            )
                        }
                    },
                )
            } else {
                TopAppBar(title = { Text(tab.label) })
            }
        },
        bottomBar = {
            if (ready == null || openStatus != null) return@Scaffold
            NavigationBar {
                Tab.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        icon = {
                            if (entry == Tab.RESPONDER && ready.pendingCount > 0) {
                                BadgedBox(badge = { Badge { Text("${ready.pendingCount}") } }) {
                                    Icon(entry.icon, contentDescription = null)
                                }
                            } else {
                                Icon(entry.icon, contentDescription = null)
                            }
                        },
                        label = { Text(entry.label) },
                    )
                }
            }
        },
    ) { padding ->
        when (val current = state) {
            UiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.semantics { testTag = "loading" })
            }

            UiState.NeedsSetup -> SetupScreen(
                today = viewModel.today(),
                isSaving = isSaving,
                onStart = viewModel::startSemester,
                modifier = Modifier.padding(padding),
            )

            is UiState.Ready -> when {
                openStatus != null -> SubjectHistoryScreen(
                    status = openStatus,
                    days = current.historyFor(openStatus.subject.id),
                    statuses = current.statuses,
                    onAnswer = viewModel::answer,
                    contentPadding = padding,
                    modifier = Modifier.fillMaxSize(),
                )

                tab == Tab.RESPONDER -> PendingScreen(
                    state = current,
                    onAnswer = viewModel::answer,
                    contentPadding = padding,
                    modifier = Modifier.fillMaxSize(),
                )

                tab == Tab.FALTAS -> SubjectsScreen(
                    state = current,
                    onOpenSubject = { openSubjectId = it },
                    contentPadding = padding,
                    modifier = Modifier.fillMaxSize(),
                )

                else -> SettingsScreen(
                    state = current,
                    isSaving = isSaving,
                    themeChoice = themeChoice,
                    onThemeChange = onThemeChange,
                    primaryReminderTime = primaryReminderTime,
                    secondaryReminderTime = secondaryReminderTime,
                    onSaveReminderTimes = onSaveReminderTimes,
                    onUpdateSemester = viewModel::updateSemester,
                    onSetTrackingStart = viewModel::setTrackingStart,
                    onSaveSubject = viewModel::saveSubject,
                    onSaveSlot = viewModel::saveSlot,
                    onRemoveSlot = viewModel::removeSlot,
                    contentPadding = padding,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
