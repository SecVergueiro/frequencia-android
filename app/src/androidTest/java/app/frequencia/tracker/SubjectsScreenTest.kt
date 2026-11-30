package app.frequencia.tracker

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.frequencia.tracker.domain.Semester
import app.frequencia.tracker.domain.Subject
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.SubjectsScreen
import app.frequencia.tracker.ui.UiState
import app.frequencia.tracker.ui.theme.FrequenciaTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubjectsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val macro = Subject("macro", "Programação Mobile II", 15, 2, 0)

    private fun state(vararg statuses: SubjectStatus) = UiState.Ready(
        semester = Semester(
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 12, 20),
            LocalDate.of(2026, 8, 1),
        ),
        today = LocalDate.of(2026, 8, 25),
        subjects = statuses.map { it.subject },
        slots = emptyList(),
        pending = emptyList(),
        statuses = statuses.toList(),
        elapsed = emptyList(),
    )

    private fun status(total: Int, subject: Subject = macro) =
        SubjectStatus(subject, totalAbsences = total, absencesRecorded = total / 2)

    private fun setContent(
        state: UiState.Ready,
        onOpenSubject: (String) -> Unit = {},
    ) {
        compose.setContent {
            FrequenciaTheme { SubjectsScreen(state, onOpenSubject, PaddingValues(0.dp)) }
        }
    }

    // --- Número em destaque: a única informação que ela abre o app para ver ---

    @Test
    fun dentroDoLimiteODestaqueContaAulas() {
        // 15 - 4 = 11 faltas restantes; 11 / 2 = 5 aulas completas.
        setContent(state(status(total = 4)))

        compose.onNodeWithText("5").assertIsDisplayed()
        compose.onNodeWithText("aulas que você ainda pode perder").assertIsDisplayed()
    }

    @Test
    fun umaAulaRestanteNaoUsaPluralEnganoso() {
        // 15 - 12 = 3 faltas restantes; 3 / 2 = 1 aula completa.
        setContent(state(status(total = 12)))

        compose.onNodeWithText("1").assertIsDisplayed()
        compose.onNodeWithText("aula que você ainda pode perder").assertIsDisplayed()
    }

    @Test
    fun noLimiteODestaqueEhZeroAulas() {
        setContent(state(status(total = 14)))

        compose.onNodeWithText("0").assertIsDisplayed()
        compose.onNodeWithText("aulas que você ainda pode perder").assertIsDisplayed()
    }

    @Test
    fun acimaDoLimiteODestaqueMudaDeUnidadeParaFaltas() {
        // 18 de 15: o excedente são 3 faltas, não 3 aulas — foi uma falta que cruzou a linha.
        setContent(state(status(total = 18)))

        compose.onNodeWithText("3").assertIsDisplayed()
        compose.onNodeWithText("faltas acima do limite").assertIsDisplayed()
    }

    @Test
    fun umaFaltaAcimaDoLimiteNaoUsaPluralEnganoso() {
        setContent(state(status(total = 16)))

        compose.onNodeWithText("1").assertIsDisplayed()
        compose.onNodeWithText("falta acima do limite").assertIsDisplayed()
    }

    // --- Números exatos continuam disponíveis ---

    @Test
    fun oTotalExatoEmFaltasContinuaVisivel() {
        setContent(state(status(total = 4)))

        compose.onNode(hasText("4 de 15 faltas", substring = true)).assertIsDisplayed()
    }

    @Test
    fun oTotalExatoAparecePorInteiroAcimaDoLimite() {
        setContent(state(status(total = 18)))

        compose.onNode(hasText("18 de 15 faltas", substring = true)).assertIsDisplayed()
    }

    // --- Métrica de frequência ---

    @Test
    fun aFrequenciaApareceAoLadoDoTotalDeFaltas() {
        setContent(state(status(total = 4)))

        // Sem aula respondida ainda no fixture, a frequência parte de 100%: estado inicial, não
        // reprovação precoce.
        compose.onNode(hasText("100% de frequência", substring = true)).assertIsDisplayed()
    }

    @Test
    fun aFrequenciaRefleteSoAsAulasRespondidasComoFuiOuFaltei() {
        val status = SubjectStatus(
            macro,
            totalAbsences = 4,
            absencesRecorded = 2,
            classesAttended = 8,
            classesAnswered = 10,
        )
        setContent(state(status))

        compose.onNode(hasText("80% de frequência", substring = true)).assertIsDisplayed()
    }

    // --- Navegação e acessibilidade ---

    @Test
    fun tocarNaDisciplinaAbreOHistoricoDela() {
        var opened: String? = null
        setContent(state(status(total = 4))) { opened = it }

        compose.onNodeWithText("Programação Mobile II").performClick()

        assertEquals("macro", opened)
    }

    @Test
    fun cadaDisciplinaEhAnunciadaComoUmaFraseUnica() {
        setContent(state(status(total = 14)))

        // Nem o selo de risco nem o medidor têm texto próprio na árvore de semântica: seriam lidos
        // em duplicidade. A frase completa vive na descrição do cartão.
        compose.onNode(
            hasContentDescription(
                "Programação Mobile II. 14 de 15 faltas. 100% de frequência. No limite. " +
                    "Não pode faltar mais. Toque para ver o histórico.",
            ),
        ).assertExists()
    }

    @Test
    fun oEstadoAcimaDoLimiteEhAnunciadoPorExtenso() {
        setContent(state(status(total = 18)))

        compose.onNode(
            hasContentDescription(
                "Programação Mobile II. 18 de 15 faltas. 100% de frequência. Acima do limite. " +
                    "3 faltas acima do limite. Toque para ver o histórico.",
            ),
        ).assertExists()
    }

    @Test
    fun disciplinasSemFaltaAparecemZeradas() {
        val outra = Subject("econ", "Algoritmos", 15, 2, 0)
        setContent(state(status(total = 0), status(total = 0, subject = outra)))

        compose.onNodeWithText("Programação Mobile II").assertIsDisplayed()
        compose.onNodeWithText("Algoritmos").assertIsDisplayed()
    }
}
