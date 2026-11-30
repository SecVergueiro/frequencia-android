package app.frequencia.tracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.ui.theme.Spacing

fun Attendance.label(): String = when (this) {
    Attendance.PRESENT -> "Fui"
    Attendance.ABSENT -> "Faltei"
    Attendance.NO_CLASS -> "Não houve aula"
}

/**
 * As três respostas possíveis para uma aula.
 *
 * Tocar na resposta já selecionada a desfaz e devolve a aula para pendente — é assim que a usuária
 * corrige um toque errado sem precisar de um menu separado.
 *
 * As três têm deliberadamente o mesmo peso visual, embora "Fui" seja de longe a resposta mais
 * frequente. Destacá-la aumentaria o toque acidental justamente na direção que corrompe o dado: o
 * aplicativo inteiro existe para o número de faltas estar certo, e um registro enviesado para
 * presença vale menos do que nenhum registro.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnswerButtons(
    selected: Attendance?,
    onSelect: (Attendance?) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Attendance.entries.forEach { attendance ->
            val isSelected = selected == attendance
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else attendance) },
                label = { Text(attendance.label()) },
                shape = FilterChipDefaults.shape,
                modifier = Modifier
                    .heightIn(min = Spacing.touchTarget)
                    .semantics {
                        stateDescription = if (isSelected) "Selecionado" else "Não selecionado"
                    },
            )
        }
    }
}
