package app.frequencia.tracker

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.frequencia.tracker.data.preferences.ThemeChoice
import app.frequencia.tracker.domain.ScheduleSlot
import app.frequencia.tracker.domain.Semester
import app.frequencia.tracker.domain.Subject
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.SettingsScreen
import app.frequencia.tracker.ui.UiState
import app.frequencia.tracker.ui.theme.FrequenciaTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Editores de disciplina e horário, sobre estado falso — sem banco. */
@RunWith(AndroidJUnit4::class)
class SettingsEditorsTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 9, 10)
    private val macro = Subject("macro", "Programação Mobile II", 15, 2, 0)
    private val direito = Subject("dir", "Fundamentos de Sistemas Operacionais e Redes", 15, 2, 0)

    private val mondaySlot = ScheduleSlot(
        id = "seg",
        subjectId = macro.id,
        dayOfWeek = DayOfWeek.MONDAY,
        startTime = LocalTime.of(20, 0),
        endTime = LocalTime.of(21, 40),
    )

    private var savedSubject: Subject? = null
    private var savedSlot: Pair<ScheduleSlot, LocalDate>? = null
    private var removedSlot: Pair<String, LocalDate>? = null
    private var chosenTheme: ThemeChoice? = null

    private fun state(absencesRecorded: Int = 0) = UiState.Ready(
        semester = Semester(LocalDate.of(2026, 8, 3), LocalDate.of(2026, 12, 18), LocalDate.of(2026, 8, 3)),
        today = today,
        subjects = listOf(macro, direito),
        slots = listOf(mondaySlot),
        pending = emptyList(),
        statuses = listOf(
            SubjectStatus(macro, totalAbsences = absencesRecorded * 2, absencesRecorded = absencesRecorded),
            SubjectStatus(direito, totalAbsences = 0, absencesRecorded = 0),
        ),
        elapsed = emptyList(),
    )

    private fun setContent(state: UiState.Ready = state()) {
        compose.setContent {
            FrequenciaTheme {
                SettingsScreen(
                    state = state,
                    isSaving = false,
                    themeChoice = ThemeChoice.SYSTEM,
                    onThemeChange = { chosenTheme = it },
                    primaryReminderTime = LocalTime.of(8, 0),
                    secondaryReminderTime = LocalTime.of(20, 0),
                    onSaveReminderTimes = { _, _ -> },
                    onUpdateSemester = { _, _ -> },
                    onSetTrackingStart = {},
                    onSaveSubject = { savedSubject = it },
                    onSaveSlot = { slot, from -> savedSlot = slot to from },
                    onRemoveSlot = { id, from -> removedSlot = id to from },
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }
    }

    /**
     * Um ModalBottomSheet ou AlertDialog ainda aberto no fim do teste mantém uma janela própria
     * viva, e o teardown do createComposeRule espera por uma Activity que nunca alcança DESTROYED —
     * a falha intermitente "Activity never becomes DESTROYED". Fechar aqui o que o teste deixou
     * aberto torna o encerramento determinístico.
     *
     * O laço existe porque as superfícies empilham: o diálogo de recálculo abre por cima do editor,
     * e cada voltar fecha uma camada. O runCatching cobre o caso em que já não há o que fechar e o
     * voltar encerraria a própria Activity.
     */
    @After
    fun fecharSuperficiesModais() {
        repeat(3) {
            val aindaAberto = compose.onAllNodesWithText("Salvar").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Recalcular as faltas?").fetchSemanticsNodes().isNotEmpty()
            if (!aindaAberto) return
            runCatching {
                Espresso.pressBack()
                compose.waitForIdle()
            }.onFailure { return }
        }
    }

    // Identificadores próprios: o nome da disciplina aparece na lista de disciplinas e também na
    // linha do horário, então mirar pelo texto seria ambíguo.
    private fun openSubjectEditor() {
        compose.onNodeWithTag("subject-macro").performScrollTo().performClick()
    }

    private fun openSlotEditor() {
        compose.onNodeWithTag("slot-seg").performScrollTo().performClick()
    }

    // --- Editor de disciplina ---

    @Test
    fun oEditorDeDisciplinaAbrePreenchido() {
        setContent()

        openSubjectEditor()

        compose.onNodeWithText("Editar disciplina").assertIsDisplayed()
        compose.onNodeWithText("Nome da disciplina").assertIsDisplayed()
        compose.onNodeWithText("Limite de faltas").assertIsDisplayed()
        compose.onNodeWithText("Faltas por aula perdida").assertIsDisplayed()
        compose.onNodeWithText("Faltas antes do aplicativo").assertIsDisplayed()
    }

    @Test
    fun renomearUmaDisciplinaPropagaONomeNovo() {
        setContent()
        openSubjectEditor()

        compose.onNodeWithTag("field-name").performTextClearance()
        compose.onNodeWithTag("field-name").performTextInput("Macro II")
        compose.onNodeWithText("Salvar").performClick()

        assertEquals("Macro II", savedSubject?.name)
    }

    @Test
    fun nomeVazioBloqueiaComAMensagemCerta() {
        setContent()
        openSubjectEditor()

        compose.onNodeWithTag("field-name").performTextClearance()
        compose.onNodeWithText("Salvar").performClick()

        // O Material expõe a mensagem pela propriedade de erro do campo, não como texto na árvore
        // mesclada; o identificador no texto de apoio permite afirmar a cópia exata.
        compose.onNodeWithTag("field-name-support", useUnmergedTree = true)
            .assertTextEquals("Informe o nome da disciplina.")
        assertNull(savedSubject)
    }

    @Test
    fun faltasPorAusenciaZeroBloqueiaComAMensagemCerta() {
        setContent()
        openSubjectEditor()

        compose.onNodeWithTag("field-units").performTextClearance()
        compose.onNodeWithTag("field-units").performTextInput("0")
        compose.onNodeWithText("Salvar").performClick()

        compose.onNodeWithTag("field-units-support", useUnmergedTree = true)
            .assertTextEquals("Use um número maior que zero.")
        assertNull(savedSubject)
    }

    @Test
    fun mudarFaltasPorAusenciaSemHistoricoSalvaDireto() {
        setContent(state(absencesRecorded = 0))
        openSubjectEditor()

        compose.onNodeWithTag("field-units").performTextClearance()
        compose.onNodeWithTag("field-units").performTextInput("1")
        compose.onNodeWithText("Salvar").performClick()

        // Sem faltas registradas não há o que recalcular; perguntar seria ruído.
        assertEquals(1, savedSubject?.absenceUnits)
    }

    @Test
    fun mudarFaltasPorAusenciaComHistoricoMostraOTotalResultante() {
        setContent(state(absencesRecorded = 3))
        openSubjectEditor()

        compose.onNodeWithTag("field-units").performTextClearance()
        compose.onNodeWithTag("field-units").performTextInput("1")
        compose.onNodeWithText("Salvar").performClick()

        // Nada foi salvo ainda: ela vê primeiro o número que vai passar a aparecer.
        assertNull(savedSubject)
        compose.onNodeWithText("Recalcular as faltas?").assertIsDisplayed()
        compose.onNode(hasText("o total passa de 6 para 3", substring = true)).assertIsDisplayed()
    }

    @Test
    fun cancelarORecalculoNaoSalvaNada() {
        setContent(state(absencesRecorded = 3))
        openSubjectEditor()
        compose.onNodeWithTag("field-units").performTextClearance()
        compose.onNodeWithTag("field-units").performTextInput("1")
        compose.onNodeWithText("Salvar").performClick()

        compose.onNodeWithText("Manter como está").performClick()

        assertNull(savedSubject)
    }

    @Test
    fun confirmarORecalculoSalva() {
        setContent(state(absencesRecorded = 3))
        openSubjectEditor()
        compose.onNodeWithTag("field-units").performTextClearance()
        compose.onNodeWithTag("field-units").performTextInput("1")
        compose.onNodeWithText("Salvar").performClick()

        compose.onNodeWithText("Recalcular").performClick()

        assertEquals(1, savedSubject?.absenceUnits)
    }

    @Test
    fun mudarOLimiteNaoPedeRecalculo() {
        setContent(state(absencesRecorded = 3))
        openSubjectEditor()

        compose.onNodeWithTag("field-limit").performTextClearance()
        compose.onNodeWithTag("field-limit").performTextInput("20")
        compose.onNodeWithText("Salvar").performClick()

        // O limite é lido da disciplina atual; não há snapshot a reescrever.
        assertEquals(20, savedSubject?.absenceLimit)
    }

    @Test
    fun adicionarDisciplinaAbreOEditorVazio() {
        setContent()

        compose.onNodeWithText("Adicionar disciplina").performScrollTo().performClick()

        compose.onNodeWithText("Nova disciplina").assertIsDisplayed()
        compose.onNodeWithText("Nome da disciplina").assertIsDisplayed()
    }

    @Test
    fun criarDisciplinaComNomeVazioBloqueiaComAMensagemCerta() {
        setContent()
        compose.onNodeWithText("Adicionar disciplina").performScrollTo().performClick()

        compose.onNodeWithText("Salvar").performClick()

        compose.onNodeWithTag("field-name-support", useUnmergedTree = true)
            .assertTextEquals("Informe o nome da disciplina.")
        assertNull(savedSubject)
    }

    @Test
    fun criarDisciplinaSalvaComOsPadroesDaGradeCanonica() {
        setContent()
        compose.onNodeWithText("Adicionar disciplina").performScrollTo().performClick()

        compose.onNodeWithTag("field-name").performTextInput("Cálculo I")
        compose.onNodeWithText("Salvar").performClick()

        assertEquals("Cálculo I", savedSubject?.name)
        assertEquals(15, savedSubject?.absenceLimit)
        assertEquals(2, savedSubject?.absenceUnits)
        assertEquals(0, savedSubject?.initialAbsenceBalance)
    }

    @Test
    fun criarUmaDisciplinaNaoPedeRecalculo() {
        // Diferente de editar: uma disciplina recém-criada nunca tem aula registrada.
        setContent()
        compose.onNodeWithText("Adicionar disciplina").performScrollTo().performClick()

        compose.onNodeWithTag("field-name").performTextInput("Cálculo I")
        compose.onNodeWithTag("field-units").performTextClearance()
        compose.onNodeWithTag("field-units").performTextInput("1")
        compose.onNodeWithText("Salvar").performClick()

        compose.onNodeWithText("Recalcular as faltas?").assertDoesNotExist()
        assertEquals(1, savedSubject?.absenceUnits)
    }

    @Test
    fun criarDisciplinaEncadeiaParaOEditorDeHorarioJaSelecionada() {
        setContent()
        compose.onNodeWithText("Adicionar disciplina").performScrollTo().performClick()
        compose.onNodeWithTag("field-name").performTextInput("Cálculo I")

        compose.onNodeWithText("Salvar").performClick()

        // O editor de horário abre em seguida, sem passar pelo menu de novo.
        compose.onNodeWithText("Dia da semana").assertIsDisplayed()
        assertEquals("Cálculo I", savedSubject?.name)
    }

    // --- Editor de horário ---

    @Test
    fun oEditorDeHorarioAbrePreenchido() {
        setContent()

        openSlotEditor()

        compose.onNodeWithText("Editar horário").assertIsDisplayed()
        compose.onNodeWithText("Vale a partir de").assertIsDisplayed()
        compose.onNodeWithText("Remover horário").assertIsDisplayed()
    }

    @Test
    fun salvarUmHorarioUsaAVigenciaEscolhida() {
        setContent()
        openSlotEditor()

        compose.onNodeWithText("Salvar").performClick()

        assertEquals("seg", savedSlot?.first?.id)
        // A vigência padrão é hoje, nunca uma data passada.
        assertEquals(today, savedSlot?.second)
    }

    @Test
    fun removerExigeConfirmacaoEManterHorarioNaoPropagaNada() {
        setContent()
        openSlotEditor()

        compose.onNodeWithText("Remover horário").performClick()
        compose.onNodeWithText("Remover horário?").assertIsDisplayed()
        compose.onNode(hasText("O histórico será mantido", substring = true)).assertIsDisplayed()
        compose.onNodeWithText("Manter horário").performClick()

        assertNull(removedSlot)
    }

    @Test
    fun confirmarARemocaoPropagaOIdEaVigencia() {
        setContent()
        openSlotEditor()

        compose.onNodeWithText("Remover horário").performClick()
        compose.onNodeWithText("Remover").performClick()

        assertEquals("seg" to today, removedSlot)
    }

    @Test
    fun adicionarHorarioAbreOEditorVazio() {
        setContent()

        compose.onNodeWithText("Adicionar horário").performScrollTo().performClick()

        compose.onNodeWithText("Dia da semana").assertIsDisplayed()
        // Não há o que remover em um horário que ainda não existe.
        compose.onNodeWithText("Remover horário").assertDoesNotExist()
    }

    @Test
    fun umHorarioNovoRecebeUmIdProprio() {
        setContent()
        compose.onNodeWithText("Adicionar horário").performScrollTo().performClick()

        compose.onNodeWithText("Salvar").performClick()

        // Nunca reaproveita o id de um horário existente, que poderia estar apenas desativado.
        assertEquals(false, savedSlot?.first?.id == mondaySlot.id)
        assertEquals(true, savedSlot?.first?.id?.isNotBlank())
    }

    @Test
    fun nomeLongoDeDisciplinaApareceInteiroNoSeletor() {
        setContent()

        openSlotEditor()

        // Aparece na lista de disciplinas atrás do modal e no seletor dentro dele; ambos inteiros.
        compose.onAllNodesWithText("Fundamentos de Sistemas Operacionais e Redes")
            .assertCountEquals(2)
    }

    // --- Grade e acompanhamento ---

    @Test
    fun aGradeMostraOsHorariosAgrupadosPorDia() {
        setContent()

        compose.onNodeWithText("Segunda").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("20:00 – 21:40").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun oResumoDaDisciplinaMostraAsTresRegras() {
        setContent()

        compose.onNodeWithTag("subject-macro")
            .performScrollTo()
            .assertContentDescriptionContains(
                "Limite 15 faltas · cada aula vale 2 · 0 antes do app",
                substring = true,
            )
    }

    @Test
    fun salvarAcompanhamentoFicaDesabilitadoSemMudanca() {
        setContent()

        compose.onNodeWithText("Salvar início").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun aGradeVaziaExplicaOQueFazer() {
        setContent(state().copy(slots = emptyList()))

        compose.onNode(hasText("Nenhum horário na grade", substring = true))
            .performScrollTo()
            .assertIsDisplayed()
    }

    // --- Lembretes ---

    @Test
    fun osHorariosDeLembretePartemDosPadroes() {
        setContent()

        compose.onNodeWithText("Lembrete principal").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Repetição").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("08:00").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("20:00").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun salvarHorariosFicaDesabilitadoSemMudanca() {
        setContent()

        compose.onNodeWithText("Salvar horários").performScrollTo().assertIsNotEnabled()
    }

    // --- Aparência ---

    @Test
    fun escolherOTemaEscuroPropagaAEscolha() {
        setContent()

        compose.onNodeWithTag("theme-DARK").performScrollTo().performClick()

        assertEquals(ThemeChoice.DARK, chosenTheme)
    }

    @Test
    fun asTresOpcoesDeTemaEstaoDisponiveis() {
        setContent()

        compose.onNodeWithText("Claro").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Escuro").assertIsDisplayed()
        compose.onNodeWithText("Sistema").assertIsDisplayed()
    }
}
