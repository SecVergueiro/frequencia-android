package app.frequencia.tracker.domain

import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Grade de exemplo pré-carregada no primeiro uso.
 *
 * Ela existe para que a primeira tela já mostre aulas reais sem cadastro
 * (CONF-01). Todos os valores permanecem editáveis a partir da Fase 2.
 *
 * Os identificadores são estáveis e legíveis de propósito: uma reconciliação ou reinstalação
 * precisa reencontrar o mesmo horário, e a identidade nunca pode depender do texto do nome.
 */
object CanonicalAcademicDefaults {

    /** Limite de faltas por disciplina informado pela usuária. */
    const val DEFAULT_ABSENCE_LIMIT: Int = 15

    /** Uma ausência em aula de 1h40 soma 2 faltas. */
    const val DEFAULT_ABSENCE_UNITS: Int = 2

    /** O semestre ainda não começou, então não há faltas anteriores a importar. */
    const val DEFAULT_INITIAL_BALANCE: Int = 0

    private const val ALGORITMOS = "algoritmos"
    private const val FUNDAMENTOS_SISTEMAS = "fundamentos-sistemas"
    private const val PROGRAMACAO_MOBILE_II = "programacao-mobile-ii"
    private const val TECNICAS_PESQUISA_COMPUTACAO = "tecnicas-pesquisa-computacao"
    private const val BANCO_DE_DADOS = "banco-de-dados"

    val subjects: List<Subject> = listOf(
        subject(ALGORITMOS, "Algoritmos"),
        subject(FUNDAMENTOS_SISTEMAS, "Fundamentos de Sistemas Operacionais e Redes"),
        subject(PROGRAMACAO_MOBILE_II, "Programação Mobile II"),
        subject(TECNICAS_PESQUISA_COMPUTACAO, "Técnicas de Pesquisa em Computação"),
        subject(BANCO_DE_DADOS, "Banco de Dados"),
    )

    val slots: List<ScheduleSlot> = listOf(
        slot(DayOfWeek.MONDAY, 20, 0, ALGORITMOS),
        slot(DayOfWeek.TUESDAY, 18, 0, FUNDAMENTOS_SISTEMAS),
        slot(DayOfWeek.TUESDAY, 20, 0, PROGRAMACAO_MOBILE_II),
        slot(DayOfWeek.WEDNESDAY, 8, 0, TECNICAS_PESQUISA_COMPUTACAO),
        slot(DayOfWeek.WEDNESDAY, 18, 0, BANCO_DE_DADOS),
        slot(DayOfWeek.WEDNESDAY, 20, 0, ALGORITMOS),
        slot(DayOfWeek.THURSDAY, 18, 0, FUNDAMENTOS_SISTEMAS),
        slot(DayOfWeek.THURSDAY, 20, 0, PROGRAMACAO_MOBILE_II),
        slot(DayOfWeek.FRIDAY, 8, 0, TECNICAS_PESQUISA_COMPUTACAO),
        slot(DayOfWeek.FRIDAY, 18, 0, BANCO_DE_DADOS),
    )

    private fun subject(id: String, name: String) = Subject(
        id = id,
        name = name,
        absenceLimit = DEFAULT_ABSENCE_LIMIT,
        absenceUnits = DEFAULT_ABSENCE_UNITS,
        initialAbsenceBalance = DEFAULT_INITIAL_BALANCE,
    )

    /** Todas as aulas da grade atual duram 1h40. */
    private fun slot(day: DayOfWeek, hour: Int, minute: Int, subjectId: String): ScheduleSlot {
        val start = LocalTime.of(hour, minute)
        return ScheduleSlot(
            id = "${day.name.lowercase()}-%02d%02d-%s".format(hour, minute, subjectId),
            subjectId = subjectId,
            dayOfWeek = day,
            startTime = start,
            endTime = start.plusMinutes(100),
        )
    }
}
