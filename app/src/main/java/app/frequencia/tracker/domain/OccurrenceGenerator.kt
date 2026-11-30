package app.frequencia.tracker.domain

import java.time.LocalDate

/**
 * Deriva as aulas esperadas a partir da grade semanal.
 *
 * Esta função é deliberadamente pura: nenhum tipo Android, nenhum acesso a banco e nenhuma leitura
 * de relógio. Ela recebe datas civis ([LocalDate]) e devolve rascunhos ordenados — o que a torna
 * testável na JVM, sem emulador, e imune a fuso horário. A conversão para instantes só existirá no
 * adaptador de lembretes da Fase 3.
 */
object OccurrenceGenerator {

    /**
     * Retorna exatamente uma ocorrência para cada horário ativo em cada data válida do intervalo
     * pedido (AULA-01).
     *
     * O intervalo efetivo é a interseção fechada entre o semestre, o início do acompanhamento, o
     * intervalo pedido e a vigência de cada horário. Uma interseção vazia produz uma lista vazia.
     *
     * @param requestedRange janela a materializar. `null` significa o semestre inteiro.
     */
    fun expectedOccurrences(
        semester: Semester,
        subjects: List<Subject>,
        slots: List<ScheduleSlot>,
        requestedRange: ClosedRange<LocalDate>? = null,
    ): List<OccurrenceDraft> {
        val subjectsById = subjects.associateBy(Subject::id)

        val windowStart = maxOf(
            semester.startDate,
            semester.trackingStart,
            requestedRange?.start ?: LocalDate.MIN,
        )
        val windowEnd = minOf(
            semester.endDate,
            requestedRange?.endInclusive ?: LocalDate.MAX,
        )
        if (windowStart > windowEnd) return emptyList()

        val drafts = mutableListOf<OccurrenceDraft>()
        for (slot in slots) {
            if (!slot.active) continue
            val subject = subjectsById[slot.subjectId] ?: continue

            // Uma edição de horário só vale a partir de sua data de vigência (AULA-03).
            val slotStart = maxOf(windowStart, slot.effectiveFrom ?: LocalDate.MIN)
            if (slotStart > windowEnd) continue

            var date = slotStart.firstOnOrAfter(slot.dayOfWeek)
            while (date <= windowEnd) {
                drafts += OccurrenceDraft(
                    slotId = slot.id,
                    subjectId = slot.subjectId,
                    date = date,
                    subjectName = subject.name,
                    startTime = slot.startTime,
                    endTime = slot.endTime,
                    absenceUnits = subject.absenceUnits,
                )
                date = date.plusWeeks(1)
            }
        }

        // Ordem determinística: a mesma configuração produz sempre a mesma sequência.
        return drafts.sortedWith(
            compareBy({ it.date }, { it.startTime }, { it.slotId }),
        )
    }

    private fun LocalDate.firstOnOrAfter(day: java.time.DayOfWeek): LocalDate {
        val delta = (day.value - dayOfWeek.value + 7) % 7
        return plusDays(delta.toLong())
    }
}
