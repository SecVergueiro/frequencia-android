package app.frequencia.tracker.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.ClassOccurrence
import app.frequencia.tracker.domain.SubjectStatus

/**
 * Intercepta faltas que ultrapassariam o limite e pede confirmação mostrando o total resultante.
 *
 * Registrar nunca é impedido: a usuária precisa poder anotar o que de fato aconteceu, mesmo que o
 * número fique ruim (CALC-04). O aplicativo avisa, e ela decide.
 *
 * Existe como wrapper porque responder acontece em dois lugares — a aba Responder e o histórico de
 * uma disciplina. Duas cópias desta regra divergiriam na primeira alteração.
 */
@Composable
fun OverLimitGuard(
    statuses: List<SubjectStatus>,
    onAnswer: (ClassOccurrence, Attendance?) -> Unit,
    content: @Composable (requestAnswer: (ClassOccurrence, Attendance?) -> Unit) -> Unit,
) {
    var pending by remember { mutableStateOf<Pair<ClassOccurrence, SubjectStatus>?>(null) }

    content { occurrence, attendance ->
        val status = statuses.firstOrNull { it.subject.id == occurrence.subjectId }
        // Só uma falta nova precisa de aviso. Corrigir uma falta já registrada, ou desfazê-la, não
        // aumenta o total e passa direto.
        val isNewAbsence = attendance == Attendance.ABSENT && occurrence.answer != Attendance.ABSENT
        if (isNewAbsence && status != null && status.wouldExceedLimit) {
            pending = occurrence to status
        } else {
            onAnswer(occurrence, attendance)
        }
    }

    pending?.let { (occurrence, status) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Isso passa do limite") },
            text = {
                Text(
                    "${status.subject.name} ficará com ${status.totalAfterOneMoreAbsence} faltas, " +
                        "acima do limite de ${status.limit}.\n\n" +
                        "Você ainda pode registrar — o aplicativo só está avisando.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAnswer(occurrence, Attendance.ABSENT)
                        pending = null
                    },
                ) { Text("Registrar falta") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("Cancelar") }
            },
        )
    }
}
