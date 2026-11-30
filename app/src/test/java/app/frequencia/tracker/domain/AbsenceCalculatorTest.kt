package app.frequencia.tracker.domain

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AbsenceCalculatorTest {

    private val subject = Subject(
        id = "macro",
        name = "Programação Mobile II",
        absenceLimit = 15,
        absenceUnits = 2,
        initialAbsenceBalance = 0,
    )

    private var nextId = 1L

    private fun occurrence(answer: Attendance?, units: Int = 2) = ClassOccurrence(
        id = nextId++,
        slotId = "slot",
        subjectId = subject.id,
        date = LocalDate.of(2026, 8, 3),
        subjectName = subject.name,
        startTime = LocalTime.of(20, 0),
        endTime = LocalTime.of(21, 40),
        absenceUnits = units,
        answer = answer,
        answeredAt = answer?.let { 1L },
    )

    private fun statusOf(vararg answers: Attendance?, subject: Subject = this.subject) =
        AbsenceCalculator.statuses(listOf(subject), answers.map { occurrence(it) }).single()

    @Test
    fun `uma falta soma as unidades configuradas`() {
        assertEquals(2, statusOf(Attendance.ABSENT).totalAbsences)
    }

    @Test
    fun `presenca e aula cancelada nao somam faltas`() {
        val status = statusOf(Attendance.PRESENT, Attendance.NO_CLASS, Attendance.PRESENT)

        assertEquals(0, status.totalAbsences)
    }

    @Test
    fun `aula pendente nunca vira falta`() {
        val status = statusOf(null, null, null)

        assertEquals(0, status.totalAbsences)
        assertEquals(0, status.absencesRecorded)
    }

    @Test
    fun `o saldo inicial entra no total`() {
        val status = statusOf(
            Attendance.ABSENT,
            subject = subject.copy(initialAbsenceBalance = 6),
        )

        assertEquals(8, status.totalAbsences)
    }

    @Test
    fun `o caso 14 mais 2 igual a 16 diante do limite 15`() {
        // Sete ausências de duas unidades: 14 faltas, ainda dentro do limite de 15.
        val status = statusOf(*Array(7) { Attendance.ABSENT })

        assertEquals(14, status.totalAbsences)
        assertEquals(1, status.remaining)
        assertEquals(0, status.classesCanStillMiss)
        assertEquals(16, status.totalAfterOneMoreAbsence)
        assertTrue(status.wouldExceedLimit)
        assertEquals(RiskLevel.AT_LIMIT, status.risk)
    }

    @Test
    fun `margem em aulas usa divisao inteira`() {
        // 15 - 4 = 11 faltas restantes; 11 / 2 = 5 aulas completas.
        val status = statusOf(Attendance.ABSENT, Attendance.ABSENT)

        assertEquals(4, status.totalAbsences)
        assertEquals(11, status.remaining)
        assertEquals(5, status.classesCanStillMiss)
    }

    @Test
    fun `o limite ultrapassado e sinalizado sem impedir o registro`() {
        val status = statusOf(*Array(8) { Attendance.ABSENT })

        assertEquals(16, status.totalAbsences)
        assertEquals(-1, status.remaining)
        assertEquals(0, status.classesCanStillMiss)
        assertEquals(RiskLevel.OVER_LIMIT, status.risk)
    }

    @Test
    fun `os niveis de risco acompanham a margem restante`() {
        assertEquals(RiskLevel.SAFE, statusOf().risk)
        // 5 ausências = 10 faltas, restam 5 → 2 aulas.
        assertEquals(RiskLevel.WARNING, statusOf(*Array(5) { Attendance.ABSENT }).risk)
        assertEquals(RiskLevel.AT_LIMIT, statusOf(*Array(7) { Attendance.ABSENT }).risk)
        assertEquals(RiskLevel.OVER_LIMIT, statusOf(*Array(9) { Attendance.ABSENT }).risk)
    }

    @Test
    fun `disciplina sem aula nenhuma comeca zerada e tranquila`() {
        val status = AbsenceCalculator.statuses(listOf(subject), emptyList()).single()

        assertEquals(0, status.totalAbsences)
        assertEquals(15, status.remaining)
        assertEquals(7, status.classesCanStillMiss)
        assertFalse(status.wouldExceedLimit)
        assertEquals(RiskLevel.SAFE, status.risk)
    }

    @Test
    fun `o peso vem do snapshot da ocorrencia e nao da regra atual`() {
        // A falta foi registrada quando a regra valia 2; hoje a disciplina vale 4.
        val recorded = occurrence(Attendance.ABSENT, units = 2)
        val status = AbsenceCalculator
            .statuses(listOf(subject.copy(absenceUnits = 4)), listOf(recorded))
            .single()

        assertEquals(2, status.totalAbsences)
    }

    @Test
    fun `o limite cabe em sete aulas completas`() {
        // Limite 15 com 2 faltas por ausência: sete aulas inteiras, sobrando uma falta solta.
        assertEquals(7, statusOf().classSlots)
        assertEquals(0, statusOf().classSlotsUsed)
    }

    @Test
    fun `cada ausencia consome uma aula do medidor`() {
        assertEquals(1, statusOf(Attendance.ABSENT).classSlotsUsed)
        assertEquals(2, statusOf(Attendance.ABSENT, Attendance.ABSENT).classSlotsUsed)
    }

    @Test
    fun `o medidor enche por completo no limite e nao passa disso`() {
        assertEquals(7, statusOf(*Array(7) { Attendance.ABSENT }).classSlotsUsed)
        // Já ultrapassou; o medidor satura em vez de estourar.
        assertEquals(7, statusOf(*Array(9) { Attendance.ABSENT }).classSlotsUsed)
    }

    // --- Métrica de frequência ---

    @Test
    fun `sem aula respondida a frequencia comeca em 100 por cento`() {
        assertEquals(100.0, statusOf().attendanceRate, 0.0)
        assertEquals(100.0, statusOf(null, null).attendanceRate, 0.0)
    }

    @Test
    fun `a frequencia conta presencas sobre aulas respondidas`() {
        // 3 presenças em 5 aulas respondidas: 60%. A pendente não entra no denominador.
        val status = statusOf(
            Attendance.PRESENT,
            Attendance.PRESENT,
            Attendance.PRESENT,
            Attendance.ABSENT,
            Attendance.ABSENT,
            null,
        )

        assertEquals(3, status.classesAttended)
        assertEquals(5, status.classesAnswered)
        assertEquals(60.0, status.attendanceRate, 0.0)
    }

    @Test
    fun `aula cancelada nao conta como aula dada na frequencia`() {
        val status = statusOf(Attendance.PRESENT, Attendance.NO_CLASS)

        assertEquals(1, status.classesAnswered)
        assertEquals(100.0, status.attendanceRate, 0.0)
    }

    @Test
    fun `o saldo inicial nao entra no denominador da frequencia`() {
        // Faltas de antes do aplicativo não têm aula rastreada aqui para servir de base.
        val status = statusOf(
            Attendance.PRESENT,
            subject = subject.copy(initialAbsenceBalance = 6),
        )

        assertEquals(1, status.classesAnswered)
        assertEquals(100.0, status.attendanceRate, 0.0)
    }

    @Test
    fun `faltas de outras disciplinas nao se misturam`() {
        val outra = subject.copy(id = "outra-disciplina", name = "Algoritmos")
        val statuses = AbsenceCalculator.statuses(
            subjects = listOf(subject, outra),
            occurrences = listOf(occurrence(Attendance.ABSENT)),
        )

        assertEquals(2, statuses.first { it.subject.id == "macro" }.totalAbsences)
        assertEquals(0, statuses.first { it.subject.id == "outra-disciplina" }.totalAbsences)
    }
}
