package app.frequencia.tracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.frequencia.tracker.data.repository.AcademicRepository
import app.frequencia.tracker.domain.AbsenceCalculator
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.ClassOccurrence
import app.frequencia.tracker.domain.ScheduleSlot
import app.frequencia.tracker.domain.Semester
import app.frequencia.tracker.domain.Subject
import app.frequencia.tracker.domain.SubjectStatus
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Aulas de um mesmo dia, para os cabeçalhos de data. */
data class DaySection(
    val date: LocalDate,
    val label: String,
    val items: List<ClassOccurrence>,
)

sealed interface UiState {
    data object Loading : UiState

    /** Ainda não existe semestre: a usuária precisa informar o período. */
    data object NeedsSetup : UiState

    data class Ready(
        val semester: Semester,
        val today: LocalDate,
        val subjects: List<Subject>,
        /** Apenas horários ativos: um removido continua no banco para preservar o histórico. */
        val slots: List<ScheduleSlot>,
        /** Aulas já ocorridas e ainda sem resposta, da mais antiga para a mais recente. */
        val pending: List<DaySection>,
        val statuses: List<SubjectStatus>,
        /** Todas as aulas já ocorridas, respondidas ou não. */
        val elapsed: List<ClassOccurrence>,
    ) : UiState {
        val pendingCount: Int get() = pending.sumOf { it.items.size }

        /**
         * Quantas aulas já respondidas ficariam antes de [date] e continuariam contando.
         *
         * Sai da lista já carregada em vez de uma consulta nova: só é possível responder uma aula
         * que já aconteceu, então tudo o que interessa está em [elapsed].
         */
        fun answeredBefore(date: LocalDate): Int =
            elapsed.count { it.answer != null && it.date < date }

        /** Histórico de uma disciplina, da aula mais recente para a mais antiga. */
        fun historyFor(subjectId: String): List<DaySection> =
            elapsed.filter { it.subjectId == subjectId }.groupIntoDays(today, newestFirst = true)

        fun statusFor(subjectId: String): SubjectStatus? =
            statuses.firstOrNull { it.subject.id == subjectId }
    }
}

internal fun List<ClassOccurrence>.groupIntoDays(
    today: LocalDate,
    newestFirst: Boolean,
): List<DaySection> = groupBy { it.date }
    .toSortedMap(if (newestFirst) reverseOrder() else naturalOrder())
    .map { (date, items) ->
        DaySection(
            date = date,
            label = date.dayLabelWithDate(today),
            items = items.sortedWith(compareBy({ it.startTime }, { it.slotId })),
        )
    }

class AppViewModel(private val repository: AcademicRepository) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    val uiState: StateFlow<UiState> = combine(
        repository.observeConfiguration(),
        repository.observeOccurrences(),
    ) { configuration, occurrences ->
        if (configuration == null) return@combine UiState.NeedsSetup

        val today = repository.today()

        // O nome exibido vem da disciplina atual, não do snapshot da ocorrência. O snapshot existe
        // para proteger a aritmética das faltas — o peso — e não o rótulo. Se ela renomeia uma
        // disciplina, ver o nome antigo em aulas de agosto sugeriria duas disciplinas onde há uma.
        // Resolver na leitura mantém as duas promessas: nome novo em toda parte e linha respondida
        // intacta byte a byte.
        val subjectsById = configuration.subjects.associateBy { it.id }
        val named = occurrences.map { occurrence ->
            subjectsById[occurrence.subjectId]
                ?.takeIf { it.name != occurrence.subjectName }
                ?.let { occurrence.copy(subjectName = it.name) }
                ?: occurrence
        }

        // Uma aula futura ainda não pode ser respondida; só o que já aconteceu entra nas listas.
        val elapsed = named.filter { it.date <= today }

        UiState.Ready(
            semester = configuration.semester,
            today = today,
            subjects = configuration.subjects,
            slots = configuration.slots.filter { it.active },
            pending = elapsed.filter { it.isPending }.groupIntoDays(today, newestFirst = false),
            // O cálculo usa as ocorrências originais: o peso vem do snapshot, sempre.
            statuses = AbsenceCalculator.statuses(configuration.subjects, occurrences),
            elapsed = elapsed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState.Loading,
    )

    init {
        // Reconcilia na abertura para que aulas de uma grade recém-alterada apareçam. É seguro
        // repetir: o índice único descarta o que já existe.
        viewModelScope.launch { repository.reconcileOccurrences() }
    }

    fun today(): LocalDate = repository.today()

    fun startSemester(start: LocalDate, end: LocalDate) = save {
        repository.startSemester(start, end)
    }

    fun updateSemester(start: LocalDate, end: LocalDate) = save(
        successMessage = "Período do semestre atualizado.",
    ) {
        repository.updateSemester(start, end)
    }

    fun saveSubject(subject: Subject) = save(successMessage = "Disciplina salva.") {
        repository.saveSubject(subject)
    }

    fun saveSlot(slot: ScheduleSlot, effectiveFrom: LocalDate) =
        save(successMessage = "Horário salvo.") { repository.saveSlot(slot, effectiveFrom) }

    fun removeSlot(slotId: String, effectiveFrom: LocalDate) =
        save(successMessage = "Horário removido.") { repository.removeSlot(slotId, effectiveFrom) }

    fun setTrackingStart(date: LocalDate) =
        save(successMessage = "Acompanhamento atualizado.") { repository.setTrackingStart(date) }

    fun answer(occurrence: ClassOccurrence, attendance: Attendance?) {
        viewModelScope.launch {
            repository.answer(occurrence.id, attendance)
                .onFailure { _messages.send("Não foi possível registrar. Tente de novo.") }
        }
    }

    /** Serializa as escritas de configuração: um toque duplicado não dispara duas transações. */
    private fun save(
        successMessage: String? = null,
        block: suspend () -> Result<Unit>,
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            block()
                .onSuccess { successMessage?.let { _messages.send(it) } }
                .onFailure { _messages.send(it.message ?: "Não foi possível salvar. Tente de novo.") }
            _isSaving.value = false
        }
    }

    class Factory(private val repository: AcademicRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppViewModel(repository) as T
    }
}
