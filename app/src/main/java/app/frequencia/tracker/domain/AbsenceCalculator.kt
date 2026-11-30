package app.frequencia.tracker.domain

/** Quão perto do limite a disciplina está. */
enum class RiskLevel {
    /** Ainda pode perder três aulas ou mais. */
    SAFE,

    /** Pode perder uma ou duas aulas. */
    WARNING,

    /** Dentro do limite, mas a próxima ausência já o ultrapassa. */
    AT_LIMIT,

    /** O limite já foi ultrapassado. */
    OVER_LIMIT,
}

/**
 * Situação de faltas de uma disciplina (CALC-03).
 *
 * Todos os campos são derivados do histórico de ocorrências — nunca de um contador acumulado em
 * banco (CALC-02). Corrigir uma resposta antiga muda estes números imediatamente, sem risco de o
 * total divergir do que a usuária vê no histórico.
 */
data class SubjectStatus(
    val subject: Subject,
    val totalAbsences: Int,
    val absencesRecorded: Int,
    /** Quantas aulas respondidas como `Fui` desde que o aplicativo passou a acompanhar. */
    val classesAttended: Int = 0,
    /** Aulas já respondidas como `Fui` ou `Faltei`. `Não houve aula` não entra: não é uma aula dada. */
    val classesAnswered: Int = 0,
) {
    val limit: Int get() = subject.absenceLimit

    /**
     * Percentual de presença nas aulas já dadas (métrica de frequência).
     *
     * Sem nenhuma aula respondida ainda, fica em 100%: é o estado inicial, não uma reprovação
     * precoce. Ao contrário de [totalAbsences], não conta o saldo inicial — ele descreve faltas de
     * antes do aplicativo, período sobre o qual não há aulas dadas aqui para servir de denominador.
     */
    val attendanceRate: Double
        get() = if (classesAnswered == 0) 100.0 else 100.0 * classesAttended / classesAnswered

    /** Quantas faltas ainda cabem no limite. Negativo quando o limite foi ultrapassado. */
    val remaining: Int get() = limit - totalAbsences

    /** Quantas aulas completas ainda podem ser perdidas sem ultrapassar o limite. */
    val classesCanStillMiss: Int
        get() = if (subject.absenceUnits <= 0) 0 else maxOf(0, remaining / subject.absenceUnits)

    /**
     * Quantas aulas completas cabem no limite: sete, para limite 15 e 2 faltas por ausência.
     *
     * A interface mede em aulas, não em faltas, porque é assim que a pergunta se apresenta para a
     * usuária — "posso faltar mais quantas vezes?". A unidade "falta" é um detalhe da regra da
     * faculdade e continua visível como texto exato ao lado.
     */
    val classSlots: Int
        get() = if (subject.absenceUnits <= 0) 0 else limit / subject.absenceUnits

    /** Quantas dessas aulas já foram consumidas. */
    val classSlotsUsed: Int
        get() = (classSlots - classesCanStillMiss).coerceIn(0, classSlots)

    /** Total que a disciplina alcançaria se a próxima aula fosse marcada como falta (CALC-04). */
    val totalAfterOneMoreAbsence: Int get() = totalAbsences + subject.absenceUnits

    val wouldExceedLimit: Boolean get() = totalAfterOneMoreAbsence > limit

    val risk: RiskLevel
        get() = when {
            totalAbsences > limit -> RiskLevel.OVER_LIMIT
            classesCanStillMiss == 0 -> RiskLevel.AT_LIMIT
            classesCanStillMiss <= 2 -> RiskLevel.WARNING
            else -> RiskLevel.SAFE
        }
}

object AbsenceCalculator {

    /**
     * Calcula a situação de cada disciplina a partir do saldo inicial e das ocorrências marcadas
     * como falta (CALC-01, CALC-02).
     *
     * Aulas pendentes e marcadas como `Não houve aula` não somam nada: o silêncio nunca vira falta
     * (FREQ-03).
     */
    fun statuses(
        subjects: List<Subject>,
        occurrences: List<ClassOccurrence>,
    ): List<SubjectStatus> {
        val occurrencesBySubject = occurrences.groupBy { it.subjectId }

        return subjects.map { subject ->
            val subjectOccurrences = occurrencesBySubject[subject.id].orEmpty()
            val absences = subjectOccurrences.filter { it.answer == Attendance.ABSENT }
            val answered = subjectOccurrences.filter {
                it.answer == Attendance.PRESENT || it.answer == Attendance.ABSENT
            }
            SubjectStatus(
                subject = subject,
                // O peso vem do snapshot da ocorrência, não da configuração atual: uma regra alterada
                // hoje não pode reescrever o valor de uma falta registrada no mês passado.
                totalAbsences = subject.initialAbsenceBalance + absences.sumOf { it.absenceUnits },
                absencesRecorded = absences.size,
                classesAttended = answered.count { it.answer == Attendance.PRESENT },
                classesAnswered = answered.size,
            )
        }
    }
}
