package app.frequencia.tracker.data.db

import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.ClassOccurrence
import app.frequencia.tracker.domain.OccurrenceDraft
import app.frequencia.tracker.domain.ScheduleSlot
import app.frequencia.tracker.domain.Semester
import app.frequencia.tracker.domain.Subject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Conversão entre as linhas do banco e os modelos de domínio.
 *
 * Datas e horas são guardadas como texto ISO-8601 (`2026-08-03`, `20:00`) em vez de epoch millis.
 * Uma aula é um fato civil — "quarta às 20:00" — e não um instante: gravar epoch obrigaria a
 * escolher um fuso na escrita e reinterpretá-lo na leitura, e uma viagem ou mudança de fuso poderia
 * mover a aula de dia. Texto ISO também mantém o banco legível ao inspecioná-lo.
 */

internal fun SemesterEntity.toDomain() = Semester(
    startDate = LocalDate.parse(startDate),
    endDate = LocalDate.parse(endDate),
    trackingStart = LocalDate.parse(trackingStart),
)

internal fun Semester.toEntity() = SemesterEntity(
    startDate = startDate.toString(),
    endDate = endDate.toString(),
    trackingStart = trackingStart.toString(),
)

internal fun SubjectEntity.toDomain() = Subject(
    id = id,
    name = name,
    absenceLimit = absenceLimit,
    absenceUnits = absenceUnits,
    initialAbsenceBalance = initialAbsenceBalance,
)

internal fun Subject.toEntity() = SubjectEntity(
    id = id,
    name = name,
    absenceLimit = absenceLimit,
    absenceUnits = absenceUnits,
    initialAbsenceBalance = initialAbsenceBalance,
)

internal fun ScheduleSlotEntity.toDomain() = ScheduleSlot(
    id = id,
    subjectId = subjectId,
    dayOfWeek = DayOfWeek.of(dayOfWeek),
    startTime = LocalTime.parse(startTime),
    endTime = LocalTime.parse(endTime),
    active = active,
    effectiveFrom = effectiveFrom?.let(LocalDate::parse),
)

internal fun ScheduleSlot.toEntity() = ScheduleSlotEntity(
    id = id,
    subjectId = subjectId,
    dayOfWeek = dayOfWeek.value,
    startTime = startTime.toString(),
    endTime = endTime.toString(),
    active = active,
    effectiveFrom = effectiveFrom?.toString(),
)

internal fun ClassOccurrenceEntity.toDomain() = ClassOccurrence(
    id = id,
    slotId = slotId,
    subjectId = subjectId,
    date = LocalDate.parse(classDate),
    subjectName = subjectName,
    startTime = LocalTime.parse(startTime),
    endTime = LocalTime.parse(endTime),
    absenceUnits = absenceUnits,
    answer = answerCode?.let(Attendance::valueOf),
    answeredAt = answeredAt,
)

internal fun OccurrenceDraft.toEntity() = ClassOccurrenceEntity(
    slotId = slotId,
    subjectId = subjectId,
    classDate = date.toString(),
    subjectName = subjectName,
    startTime = startTime.toString(),
    endTime = endTime.toString(),
    absenceUnits = absenceUnits,
    answerCode = null,
    answeredAt = null,
)
