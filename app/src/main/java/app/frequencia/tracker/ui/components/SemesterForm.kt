package app.frequencia.tracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.frequencia.tracker.ui.theme.Spacing
import java.time.LocalDate

/** Datas do semestre em edição, com a validação que a tela precisa consultar. */
@Immutable
data class SemesterFormState(
    val start: LocalDate,
    val end: LocalDate,
    val showErrors: Boolean,
) {
    val endBeforeStart: Boolean get() = end < start
    val isValid: Boolean get() = !endBeforeStart
    val endError: String?
        get() = "O fim do semestre deve ser depois do início.".takeIf { showErrors && endBeforeStart }
}

class SemesterFormController(initialStart: LocalDate, initialEnd: LocalDate) {
    var state by mutableStateOf(
        SemesterFormState(start = initialStart, end = initialEnd, showErrors = false),
    )
        private set

    fun setStart(date: LocalDate) {
        state = state.copy(start = date)
    }

    fun setEnd(date: LocalDate) {
        state = state.copy(end = date)
    }

    /** Revela os erros e devolve se o formulário pode ser salvo. */
    fun validate(): Boolean {
        state = state.copy(showErrors = true)
        return state.isValid
    }

    fun reset(start: LocalDate, end: LocalDate) {
        state = SemesterFormState(start = start, end = end, showErrors = false)
    }
}

@Composable
fun rememberSemesterFormController(start: LocalDate, end: LocalDate): SemesterFormController =
    remember(start, end) { SemesterFormController(start, end) }

/**
 * Os dois campos de data do semestre.
 *
 * Compartilhado entre a configuração inicial e a aba Configurações de propósito: são o mesmo dado
 * com as mesmas regras, e duas cópias divergiriam na primeira vez que uma validação mudasse.
 */
@Composable
fun SemesterFields(
    controller: SemesterFormController,
    modifier: Modifier = Modifier,
    supportingText: String? = "Nenhuma aula é criada fora deste período.",
) {
    val state = controller.state

    Column(modifier = modifier.fillMaxWidth()) {
        DateField(
            label = "Início do semestre",
            value = state.start,
            onValueChange = controller::setStart,
        )
        Spacer(Modifier.height(Spacing.md))
        DateField(
            label = "Fim do semestre",
            value = state.end,
            onValueChange = controller::setEnd,
            supportingText = supportingText,
            errorText = state.endError,
        )
    }
}
