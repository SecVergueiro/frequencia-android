package app.frequencia.tracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OccurrenceGeneratorTest {

    // Segunda 2026-08-03 a domingo 2026-08-09: exatamente uma semana.
    private val weekStart = LocalDate.of(2026, 8, 3)
    private val weekEnd = LocalDate.of(2026, 8, 9)

    private fun semester(
        start: LocalDate = weekStart,
        end: LocalDate = weekEnd,
        tracking: LocalDate = start,
    ) = Semester(start, end, tracking)

    private fun generate(semester: Semester) = OccurrenceGenerator.expectedOccurrences(
        semester = semester,
        subjects = CanonicalAcademicDefaults.subjects,
        slots = CanonicalAcademicDefaults.slots,
    )

    @Test
    fun `uma semana da grade canonica produz as dez aulas esperadas`() {
        val drafts = generate(semester())

        assertEquals(10, drafts.size)
        assertEquals(1, drafts.count { it.date.dayOfWeek == DayOfWeek.MONDAY })
        assertEquals(2, drafts.count { it.date.dayOfWeek == DayOfWeek.TUESDAY })
        assertEquals(3, drafts.count { it.date.dayOfWeek == DayOfWeek.WEDNESDAY })
        assertEquals(2, drafts.count { it.date.dayOfWeek == DayOfWeek.THURSDAY })
        assertEquals(2, drafts.count { it.date.dayOfWeek == DayOfWeek.FRIDAY })
    }

    @Test
    fun `cada horario em cada data aparece uma unica vez`() {
        val drafts = OccurrenceGenerator.expectedOccurrences(
            semester = semester(end = weekStart.plusWeeks(8)),
            subjects = CanonicalAcademicDefaults.subjects,
            slots = CanonicalAcademicDefaults.slots,
        )

        val keys = drafts.map { it.slotId to it.date }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `aulas encostadas no mesmo dia permanecem independentes`() {
        // Quarta tem 08:00, 18:00 e 20:00 — três identidades distintas na mesma data.
        val wednesday = generate(semester()).filter { it.date.dayOfWeek == DayOfWeek.WEDNESDAY }

        assertEquals(3, wednesday.size)
        assertEquals(3, wednesday.map { it.slotId }.toSet().size)
    }

    @Test
    fun `nenhuma aula e criada antes do inicio do acompanhamento`() {
        // Acompanhamento começa na quarta: segunda e terça ficam de fora.
        val drafts = generate(semester(tracking = LocalDate.of(2026, 8, 5)))

        assertEquals(7, drafts.size)
        assertTrue(drafts.all { it.date >= LocalDate.of(2026, 8, 5) })
    }

    @Test
    fun `as fronteiras do semestre sao inclusivas`() {
        // Segunda 2026-08-03 é o único dia; só a aula de segunda existe.
        val drafts = generate(semester(start = weekStart, end = weekStart))

        assertEquals(1, drafts.size)
        assertEquals(weekStart, drafts.single().date)
    }

    @Test
    fun `intervalo invertido produz lista vazia`() {
        val drafts = generate(semester(start = weekEnd, end = weekStart))

        assertTrue(drafts.isEmpty())
    }

    @Test
    fun `horario inativo nao gera aulas`() {
        val drafts = OccurrenceGenerator.expectedOccurrences(
            semester = semester(),
            subjects = CanonicalAcademicDefaults.subjects,
            slots = CanonicalAcademicDefaults.slots.map { it.copy(active = false) },
        )

        assertTrue(drafts.isEmpty())
    }

    @Test
    fun `a vigencia de um horario limita sua primeira aula`() {
        val slot = CanonicalAcademicDefaults.slots.first { it.dayOfWeek == DayOfWeek.MONDAY }
        val drafts = OccurrenceGenerator.expectedOccurrences(
            semester = semester(end = weekStart.plusWeeks(4)),
            subjects = CanonicalAcademicDefaults.subjects,
            slots = listOf(slot.copy(effectiveFrom = weekStart.plusWeeks(2))),
        )

        assertEquals(3, drafts.size)
        assertEquals(weekStart.plusWeeks(2), drafts.first().date)
    }

    @Test
    fun `a saida e ordenada por data depois horario`() {
        val drafts = generate(semester())

        val ordered = drafts.sortedWith(compareBy({ it.date }, { it.startTime }, { it.slotId }))
        assertEquals(ordered, drafts)
    }

    @Test
    fun `gerar duas vezes produz exatamente o mesmo resultado`() {
        assertEquals(generate(semester()), generate(semester()))
    }

    @Test
    fun `snapshots copiam nome e peso da disciplina`() {
        val monday = generate(semester()).first()

        assertEquals("Algoritmos", monday.subjectName)
        assertEquals(2, monday.absenceUnits)
        assertEquals(100, java.time.Duration.between(monday.startTime, monday.endTime).toMinutes())
    }
}
