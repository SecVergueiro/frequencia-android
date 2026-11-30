package app.frequencia.tracker

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.ClassOccurrence
import app.frequencia.tracker.domain.Semester
import app.frequencia.tracker.domain.Subject
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.DaySection
import app.frequencia.tracker.ui.PendingScreen
import app.frequencia.tracker.ui.UiState
import app.frequencia.tracker.ui.theme.FrequenciaTheme
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PendingScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 8, 25)
    private val yesterday = today.minusDays(1)
    private val macro = Subject("macro", "Programação Mobile II", 15, 2, 0)

    private fun occurrence(
        id: Long = 1,
        subject: Subject = macro,
        answer: Attendance? = null,
    ) = ClassOccurrence(
        id = id,
        slotId = "slot-$id",
        subjectId = subject.id,
        date = yesterday,
        subjectName = subject.name,
        startTime = LocalTime.of(20, 0),
        endTime = LocalTime.of(21, 40),
        absenceUnits = subject.absenceUnits,
        answer = answer,
        answeredAt = null,
    )

    private fun state(
        pending: List<ClassOccurrence> = listOf(occurrence()),
        totalAbsences: Int = 0,
        subject: Subject = macro,
    ) = UiState.Ready(
        semester = Semester(
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 12, 20),
            LocalDate.of(2026, 8, 1),
        ),
        today = today,
        subjects = listOf(subject),
        slots = emptyList(),
        pending = if (pending.isEmpty()) {
            emptyList()
        } else {
            listOf(DaySection(yesterday, "Ontem · seg., 24 de ago.", pending))
        },
        statuses = listOf(
            SubjectStatus(subject, totalAbsences, absencesRecorded = totalAbsences / 2),
        ),
        elapsed = pending,
    )

    private fun setContent(
        state: UiState.Ready,
        onAnswer: (ClassOccurrence, Attendance?) -> Unit = { _, _ -> },
    ) {
        compose.setContent {
            FrequenciaTheme { PendingScreen(state, onAnswer, PaddingValues(0.dp)) }
        }
    }

    @Test
    fun aulaPendenteAparceComAsTresRespostas() {
        setContent(state())

        compose.onNodeWithText("Ontem · seg., 24 de ago.").assertIsDisplayed()
        compose.onNodeWithText("Programação Mobile II").assertIsDisplayed()
        compose.onNodeWithText("20:00 – 21:40").assertIsDisplayed()
        compose.onNodeWithText("Fui").assertIsDisplayed()
        compose.onNodeWithText("Faltei").assertIsDisplayed()
        compose.onNodeWithText("Não houve aula").assertIsDisplayed()
    }

    @Test
    fun semPendenciasMostraOEstadoVazio() {
        setContent(state(pending = emptyList()))

        compose.onNodeWithText("Tudo respondido").assertIsDisplayed()
        compose.onNodeWithText("Nenhuma aula esperando resposta.").assertIsDisplayed()
    }

    @Test
    fun responderPropagaAAcao() {
        var answered: Pair<Long, Attendance?>? = null
        setContent(state()) { o, a -> answered = o.id to a }

        compose.onNodeWithText("Fui").performClick()

        assertEquals(1L to Attendance.PRESENT, answered)
    }

    @Test
    fun tocarNaRespostaSelecionadaADesfaz() {
        var answered: Pair<Long, Attendance?>? = null
        setContent(state(pending = listOf(occurrence(answer = Attendance.PRESENT)))) { o, a ->
            answered = o.id to a
        }

        compose.onNodeWithText("Fui").performClick()

        assertEquals(1L, answered?.first)
        assertNull(answered?.second)
    }

    @Test
    fun nomeLongoDeDisciplinaNaoEhTruncado() {
        val longo = Subject("dir", "Fundamentos de Sistemas Operacionais e Redes", 15, 2, 0)
        setContent(state(pending = listOf(occurrence(subject = longo)), subject = longo))

        // Encontrável por texto exato: com reticências, não seria.
        compose.onNodeWithText("Fundamentos de Sistemas Operacionais e Redes").assertIsDisplayed()
    }

    @Test
    fun faltaAcimaDoLimitePedeConfirmacaoAntesDeRegistrar() {
        var answered: Pair<Long, Attendance?>? = null
        setContent(state(totalAbsences = 14)) { o, a -> answered = o.id to a }

        compose.onNodeWithText("Faltei").performClick()

        // Nada foi gravado ainda: primeiro a usuária vê o total resultante.
        assertNull(answered)
        compose.onNodeWithText("Isso passa do limite").assertIsDisplayed()
        compose.onNode(hasText("ficará com 16 faltas", substring = true)).assertIsDisplayed()
        compose.onNode(hasText("acima do limite de 15", substring = true)).assertIsDisplayed()
    }

    @Test
    fun cancelarOAvisoNaoRegistraNada() {
        var answered: Pair<Long, Attendance?>? = null
        setContent(state(totalAbsences = 14)) { o, a -> answered = o.id to a }

        compose.onNodeWithText("Faltei").performClick()
        compose.onNodeWithText("Cancelar").performClick()

        assertNull(answered)
        compose.onNodeWithText("Isso passa do limite").assertDoesNotExist()
    }

    @Test
    fun confirmarOAvisoRegistraAFalta() {
        var answered: Pair<Long, Attendance?>? = null
        setContent(state(totalAbsences = 14)) { o, a -> answered = o.id to a }

        compose.onNodeWithText("Faltei").performClick()
        compose.onNodeWithText("Registrar falta").performClick()

        assertEquals(1L to Attendance.ABSENT, answered)
    }

    @Test
    fun presencaNaoDisparaOAvisoDeLimite() {
        var answered: Pair<Long, Attendance?>? = null
        setContent(state(totalAbsences = 14)) { o, a -> answered = o.id to a }

        compose.onNodeWithText("Fui").performClick()

        assertEquals(1L to Attendance.PRESENT, answered)
    }

    @Test
    fun desfazerUmaFaltaJaRegistradaNaoPedeConfirmacao() {
        var answered: Pair<Long, Attendance?>? = null
        // A disciplina já está no limite e esta aula já é uma falta; desfazê-la só reduz o total.
        setContent(
            state(pending = listOf(occurrence(answer = Attendance.ABSENT)), totalAbsences = 14),
        ) { o, a -> answered = o.id to a }

        compose.onNodeWithText("Faltei").performClick()

        assertEquals(1L, answered?.first)
        assertNull(answered?.second)
        compose.onNodeWithText("Isso passa do limite").assertDoesNotExist()
    }
}
