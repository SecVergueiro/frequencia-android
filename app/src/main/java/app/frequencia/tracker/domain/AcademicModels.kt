package app.frequencia.tracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Resposta da usuária para uma aula esperada.
 *
 * A ausência de resposta é representada por `null` em [ClassOccurrence.answer] — nunca por um valor
 * desta enum. Uma aula sem resposta permanece pendente e jamais é convertida em falta (FREQ-03).
 */
enum class Attendance {
    /** Fui. */
    PRESENT,

    /** Faltei — soma [ClassOccurrence.absenceUnits] ao total da disciplina. */
    ABSENT,

    /** Não houve aula — não conta presença nem falta. */
    NO_CLASS,
}

/**
 * Disciplina do semestre.
 *
 * @param absenceUnits quantas faltas uma ausência soma. Vale 2 para as aulas de 1h40 da grade atual.
 * @param initialAbsenceBalance faltas acumuladas antes de o aplicativo passar a acompanhar.
 */
data class Subject(
    val id: String,
    val name: String,
    val absenceLimit: Int,
    val absenceUnits: Int,
    val initialAbsenceBalance: Int,
)

/** Horário semanal recorrente da grade. */
data class ScheduleSlot(
    val id: String,
    val subjectId: String,
    val dayOfWeek: DayOfWeek,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val active: Boolean = true,
    /** Primeira data em que este horário passa a valer. `null` significa "desde o início do semestre". */
    val effectiveFrom: LocalDate? = null,
)

/**
 * Período letivo em vigor.
 *
 * @param trackingStart primeira data para a qual ocorrências são criadas. Nenhuma aula anterior a
 *   ela é materializada (CONF-05). Enquanto a Fase 2 não expõe esse campo, ele é igual a [startDate].
 */
data class Semester(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val trackingStart: LocalDate,
)

/**
 * Uma aula esperada em uma data concreta.
 *
 * Os campos [subjectName], [startTime], [endTime] e [absenceUnits] são *snapshots*: cópias do estado
 * da configuração no momento em que a ocorrência foi criada. Eles nunca são reescritos por edições
 * posteriores da grade, de modo que o histórico não pode ser reinterpretado retroativamente (AULA-03).
 */
data class ClassOccurrence(
    val id: Long,
    val slotId: String,
    val subjectId: String,
    val date: LocalDate,
    val subjectName: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val absenceUnits: Int,
    val answer: Attendance?,
    val answeredAt: Long?,
) {
    val isPending: Boolean get() = answer == null
}

/** Uma ocorrência ainda não persistida, produzida por [OccurrenceGenerator]. */
data class OccurrenceDraft(
    val slotId: String,
    val subjectId: String,
    val date: LocalDate,
    val subjectName: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val absenceUnits: Int,
)

/** Configuração acadêmica completa e ativa. */
data class AcademicConfiguration(
    val semester: Semester,
    val subjects: List<Subject>,
    val slots: List<ScheduleSlot>,
)
