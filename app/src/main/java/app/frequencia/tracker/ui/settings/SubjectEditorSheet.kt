package app.frequencia.tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import app.frequencia.tracker.domain.CanonicalAcademicDefaults
import app.frequencia.tracker.domain.Subject
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.SectionHeader
import app.frequencia.tracker.ui.theme.Spacing
import java.util.UUID

/** Um número inteiro em edição, guardado como texto para que o campo possa ficar vazio. */
private data class IntField(val text: String) {
    val value: Int? get() = text.trim().toIntOrNull()
}

/**
 * Editor de disciplina (CONF-03) — também usado para criar uma disciplina nova.
 *
 * "Faltas por aula perdida" é o único campo aqui que mexe em aulas já registradas. Quando ele muda e já
 * existem faltas, o aplicativo mostra o total resultante antes de aplicar — mudar em silêncio um
 * número que a usuária vê todo dia seria o pior comportamento possível. Ao criar, [status] é `null`:
 * não há aula nenhuma ainda, então esse recálculo nunca se aplica.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectEditorSheet(
    status: SubjectStatus?,
    onDismiss: () -> Unit,
    onSave: (Subject) -> Unit,
) {
    val isCreating = status == null
    // Os mesmos padrões da grade canônica: é o que a usuária já conhece de "faltas por aula perdida"
    // e "limite", então herdá-los poupa a disciplina nova de começar com zero em tudo.
    val original = status?.subject ?: remember {
        Subject(
            id = UUID.randomUUID().toString(),
            name = "",
            absenceLimit = CanonicalAcademicDefaults.DEFAULT_ABSENCE_LIMIT,
            absenceUnits = CanonicalAcademicDefaults.DEFAULT_ABSENCE_UNITS,
            initialAbsenceBalance = CanonicalAcademicDefaults.DEFAULT_INITIAL_BALANCE,
        )
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(original.name) }
    var limit by remember { mutableStateOf(IntField(original.absenceLimit.toString())) }
    var units by remember { mutableStateOf(IntField(original.absenceUnits.toString())) }
    var balance by remember { mutableStateOf(IntField(original.initialAbsenceBalance.toString())) }
    var showErrors by remember { mutableStateOf(false) }
    var confirmingRecalculation by remember { mutableStateOf<Subject?>(null) }

    // "Tem erro" e "mostrar o erro" são coisas separadas de propósito. Se a validade dependesse de
    // showErrors, o primeiro clique em Salvar leria a validade da composição anterior — quando
    // showErrors ainda era falso e nenhum erro existia — e gravaria um valor inválido.
    val nameInvalid = name.isBlank()
    val limitInvalid = limit.value == null || limit.value!! < 0
    val unitsInvalid = units.value == null || units.value!! <= 0
    val balanceInvalid = balance.value == null || balance.value!! < 0
    val isValid = !nameInvalid && !limitInvalid && !unitsInvalid && !balanceInvalid

    val nameError = "Informe o nome da disciplina.".takeIf { showErrors && nameInvalid }
    val limitError = "Use zero ou um número maior.".takeIf { showErrors && limitInvalid }
    val unitsError = "Use um número maior que zero.".takeIf { showErrors && unitsInvalid }
    val balanceError = "Use zero ou um número maior.".takeIf { showErrors && balanceInvalid }

    fun edited() = original.copy(
        name = name.trim(),
        absenceLimit = limit.value ?: original.absenceLimit,
        absenceUnits = units.value ?: original.absenceUnits,
        initialAbsenceBalance = balance.value ?: original.initialAbsenceBalance,
    )

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md)
                .padding(bottom = Spacing.xl)
                .navigationBarsPadding(),
        ) {
            SectionHeader(if (isCreating) "Nova disciplina" else "Editar disciplina")

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome da disciplina") },
                isError = nameError != null,
                supportingText = nameError?.let {
                    { Text(it, modifier = Modifier.testTag("field-name-support")) }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("field-name"),
            )
            Spacer(Modifier.height(Spacing.md))

            NumberField(
                tag = "field-limit",
                label = "Limite de faltas",
                field = limit,
                onChange = { limit = it },
                errorText = limitError,
            )
            Spacer(Modifier.height(Spacing.md))

            NumberField(
                tag = "field-units",
                label = "Faltas por aula perdida",
                field = units,
                onChange = { units = it },
                errorText = unitsError,
                supportingText = "Cada aula que você perde soma esse tanto.",
            )
            Spacer(Modifier.height(Spacing.md))

            NumberField(
                tag = "field-balance",
                label = "Faltas antes do aplicativo",
                field = balance,
                onChange = { balance = it },
                errorText = balanceError,
                supportingText = "Faltas que você já tinha quando começou a usar.",
            )

            Spacer(Modifier.height(Spacing.xl))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = Spacing.touchTarget),
                ) { Text("Cancelar") }
                Button(
                    onClick = {
                        showErrors = true
                        if (!isValid) return@Button
                        val subject = edited()
                        // Mexer no peso da falta reescreve aulas já registradas; ela precisa ver o
                        // número resultante antes, não depois. Uma disciplina nova nunca tem aula
                        // registrada, então esse recálculo não existe para ela.
                        if (!isCreating &&
                            subject.absenceUnits != original.absenceUnits &&
                            status.absencesRecorded > 0
                        ) {
                            confirmingRecalculation = subject
                        } else {
                            onSave(subject)
                        }
                    },
                    modifier = Modifier.heightIn(min = Spacing.touchTarget),
                ) { Text("Salvar") }
            }
        }
    }

    confirmingRecalculation?.let { subject ->
        val newTotal = subject.initialAbsenceBalance + (status?.absencesRecorded ?: 0) * subject.absenceUnits
        AlertDialog(
            onDismissRequest = { confirmingRecalculation = null },
            title = { Text("Recalcular as faltas?") },
            text = {
                val ausencias = if ((status?.absencesRecorded ?: 0) == 1) "ausência" else "ausências"
                val faltas = if (subject.absenceUnits == 1) "falta" else "faltas"
                Text(
                    buildString {
                        append("Você já registrou ${(status?.absencesRecorded ?: 0)} $ausencias ")
                        append("em ${original.name}.\n\n")
                        append("Passar para ${subject.absenceUnits} $faltas por aula ")
                        append("recalcula todas elas: o total passa de ")
                        append("${status?.totalAbsences ?: 0} para $newTotal.")
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSave(subject)
                        confirmingRecalculation = null
                    },
                ) { Text("Recalcular") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRecalculation = null }) {
                    Text("Manter como está")
                }
            },
        )
    }
}

@Composable
private fun NumberField(
    tag: String,
    label: String,
    field: IntField,
    onChange: (IntField) -> Unit,
    errorText: String?,
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = field.text,
        // Contadores acadêmicos são inteiros; filtrar aqui impede vírgula, sinal e ponto de chegarem
        // ao domínio.
        onValueChange = { input -> onChange(IntField(input.filter(Char::isDigit))) },
        label = { Text(label) },
        isError = errorText != null,
        supportingText = (errorText ?: supportingText)?.let {
            { Text(it, modifier = Modifier.testTag("$tag-support")) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
    )
}
