package app.frequencia.tracker

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.frequencia.tracker.data.db.AcademicDatabase
import app.frequencia.tracker.data.repository.AcademicRepository
import app.frequencia.tracker.domain.AbsenceCalculator
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.ScheduleSlot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Edição de grade com data de vigência (AULA-03).
 *
 * O banco é construído com as chaves estrangeiras ligadas. Sem isso, o caso de remoção provaria o
 * contrário do que promete: `RESTRICT` simplesmente não dispararia.
 */
@RunWith(AndroidJUnit4::class)
class ScheduleEditingTest {

    private lateinit var database: AcademicDatabase
    private lateinit var repository: AcademicRepository

    // Segunda 03/08 a domingo 30/08: quatro semanas cheias.
    private val start = LocalDate.of(2026, 8, 3)
    private val end = LocalDate.of(2026, 8, 30)
    private val week3Monday = LocalDate.of(2026, 8, 17)

    @Before
    fun setUp() {
        database = AcademicDatabase.buildInMemory(ApplicationProvider.getApplicationContext())
        repository = AcademicRepository(database)
    }

    @After
    fun tearDown() = database.close()

    private suspend fun occurrences() = repository.observeOccurrences().first()

    private suspend fun config() = repository.observeConfiguration().first()!!

    private suspend fun mondaySlot(): ScheduleSlot =
        config().slots.first { it.dayOfWeek == DayOfWeek.MONDAY }

    private suspend fun startSemester() = repository.startSemester(start, end).getOrThrow()

    // --- Editar horário ---

    @Test
    fun editarUmHorarioMudaSoAsAulasAPartirDaVigencia() = runTest {
        startSemester()
        val slot = mondaySlot()
        val antes = occurrences().filter { it.slotId == slot.id }

        repository.saveSlot(slot.copy(startTime = LocalTime.of(19, 0), endTime = LocalTime.of(20, 40)), week3Monday)
            .getOrThrow()

        val depois = occurrences().filter { it.slotId == slot.id }
        // As duas primeiras segundas mantêm o horário antigo.
        assertEquals(antes.filter { it.date < week3Monday }, depois.filter { it.date < week3Monday })
        // As seguintes usam o horário novo.
        assertTrue(depois.filter { it.date >= week3Monday }.all { it.startTime == LocalTime.of(19, 0) })
    }

    @Test
    fun umaAulaRespondidaAntesDaVigenciaFicaIdenticaAteOUltimoCampo() = runTest {
        startSemester()
        val slot = mondaySlot()
        val respondida = occurrences().first { it.slotId == slot.id && it.date < week3Monday }
        repository.answer(respondida.id, Attendance.ABSENT).getOrThrow()
        val antes = occurrences().first { it.id == respondida.id }

        repository.saveSlot(slot.copy(startTime = LocalTime.of(7, 0), endTime = LocalTime.of(8, 40)), week3Monday)
            .getOrThrow()

        // Igualdade de data class cobre id, snapshots, resposta e answeredAt de uma vez.
        assertEquals(antes, occurrences().first { it.id == respondida.id })
    }

    @Test
    fun umaAulaRespondidaDepoisDaVigenciaSobreviveIntacta() = runTest {
        startSemester()
        val slot = mondaySlot()
        val futura = occurrences().first { it.slotId == slot.id && it.date >= week3Monday }
        repository.answer(futura.id, Attendance.PRESENT).getOrThrow()
        val antes = occurrences().first { it.id == futura.id }

        repository.saveSlot(slot.copy(startTime = LocalTime.of(7, 0), endTime = LocalTime.of(8, 40)), week3Monday)
            .getOrThrow()

        // O índice único impede que a versão nova daquela data substitua a linha respondida.
        assertEquals(antes, occurrences().first { it.id == futura.id })
    }

    @Test
    fun repetirAMesmaEdicaoNaoMudaMaisNada() = runTest {
        startSemester()
        val slot = mondaySlot()
        val editado = slot.copy(startTime = LocalTime.of(19, 0), endTime = LocalTime.of(20, 40))
        repository.saveSlot(editado, week3Monday).getOrThrow()
        val primeira = occurrences()

        repository.saveSlot(editado, week3Monday).getOrThrow()

        assertEquals(primeira.map { it.slotId to it.date }, occurrences().map { it.slotId to it.date })
    }

    @Test
    fun reconciliarDepoisDeEditarNaoRecriaNada() = runTest {
        startSemester()
        val slot = mondaySlot()
        repository.saveSlot(slot.copy(startTime = LocalTime.of(19, 0), endTime = LocalTime.of(20, 40)), week3Monday)
            .getOrThrow()
        val depoisDaEdicao = occurrences().size

        repeat(3) { repository.reconcileOccurrences().getOrThrow() }

        assertEquals(depoisDaEdicao, occurrences().size)
    }

    @Test
    fun umHorarioComFimAntesDoInicioEhRecusado() = runTest {
        startSemester()
        val slot = mondaySlot()
        val antes = occurrences().size

        val result = repository.saveSlot(
            slot.copy(startTime = LocalTime.of(20, 0), endTime = LocalTime.of(19, 0)),
            week3Monday,
        )

        assertTrue(result.isFailure)
        assertEquals(antes, occurrences().size)
    }

    @Test
    fun umaVigenciaForaDoSemestreEhRecusadaSemEscrever() = runTest {
        startSemester()
        val slot = mondaySlot()
        val antes = occurrences()

        val result = repository.saveSlot(
            slot.copy(startTime = LocalTime.of(19, 0), endTime = LocalTime.of(20, 40)),
            end.plusMonths(1),
        )

        assertTrue(result.isFailure)
        assertEquals(antes, occurrences())
    }

    // --- Criar horário ---

    @Test
    fun umHorarioNovoSoCriaAulasAPartirDaSuaVigencia() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }
        val novo = ScheduleSlot(
            id = UUID.randomUUID().toString(),
            subjectId = macro.id,
            dayOfWeek = DayOfWeek.SATURDAY,
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(10, 40),
        )

        repository.saveSlot(novo, week3Monday).getOrThrow()

        val criadas = occurrences().filter { it.slotId == novo.id }
        assertEquals(2, criadas.size) // sábados 22/08 e 29/08
        assertTrue(criadas.all { it.date >= week3Monday })
    }

    // --- Remover horário ---

    @Test
    fun removerUmHorarioComAulasRespondidasNaoQuebraAChaveEstrangeira() = runTest {
        startSemester()
        val slot = mondaySlot()
        val respondida = occurrences().first { it.slotId == slot.id }
        repository.answer(respondida.id, Attendance.ABSENT).getOrThrow()

        val result = repository.removeSlot(slot.id, week3Monday)

        assertTrue(result.isSuccess)
        assertNotNull(occurrences().firstOrNull { it.id == respondida.id })
    }

    @Test
    fun removerDesativaOHorarioEApagaSoAsFuturasSemResposta() = runTest {
        startSemester()
        val slot = mondaySlot()

        repository.removeSlot(slot.id, week3Monday).getOrThrow()

        assertFalse(config().slots.first { it.id == slot.id }.active)
        val restantes = occurrences().filter { it.slotId == slot.id }
        assertTrue(restantes.all { it.date < week3Monday })
    }

    @Test
    fun umHorarioRemovidoNaoVoltaAoReconciliar() = runTest {
        startSemester()
        val slot = mondaySlot()
        repository.removeSlot(slot.id, week3Monday).getOrThrow()
        val depoisDaRemocao = occurrences().filter { it.slotId == slot.id }

        repeat(3) { repository.reconcileOccurrences().getOrThrow() }

        assertEquals(depoisDaRemocao, occurrences().filter { it.slotId == slot.id })
    }

    // --- Editar disciplina ---

    @Test
    fun mudarOLimiteAlteraAMargemSemTocarEmAulaNenhuma() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }
        val antes = occurrences()

        repository.saveSubject(macro.copy(absenceLimit = 20)).getOrThrow()

        assertEquals(antes, occurrences())
        val status = AbsenceCalculator.statuses(config().subjects, occurrences())
            .first { it.subject.id == macro.id }
        assertEquals(20, status.limit)
    }

    @Test
    fun mudarOSaldoInicialEntraNoTotalSemTocarEmAulaNenhuma() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }
        val antes = occurrences()

        repository.saveSubject(macro.copy(initialAbsenceBalance = 6)).getOrThrow()

        assertEquals(antes, occurrences())
        val status = AbsenceCalculator.statuses(config().subjects, occurrences())
            .first { it.subject.id == macro.id }
        assertEquals(6, status.totalAbsences)
    }

    @Test
    fun mudarFaltasPorAusenciaRecalculaTambemAsJaRespondidas() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }
        val aulas = occurrences().filter { it.subjectId == macro.id }.take(3)
        aulas.forEach { repository.answer(it.id, Attendance.ABSENT).getOrThrow() }
        assertEquals(6, totalFor(macro.id)) // 3 ausências × 2

        // A regra sempre esteve errada: a faculdade conta 1 falta por aula, não 2.
        repository.saveSubject(macro.copy(absenceUnits = 1)).getOrThrow()

        assertEquals(3, totalFor(macro.id))
        assertTrue(occurrences().filter { it.subjectId == macro.id }.all { it.absenceUnits == 1 })
    }

    @Test
    fun mudarFaltasPorAusenciaNaoApagaResposta() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }
        val aula = occurrences().first { it.subjectId == macro.id }
        repository.answer(aula.id, Attendance.ABSENT).getOrThrow()

        repository.saveSubject(macro.copy(absenceUnits = 1)).getOrThrow()

        val depois = occurrences().first { it.id == aula.id }
        assertEquals(Attendance.ABSENT, depois.answer)
        assertNotNull(depois.answeredAt)
    }

    @Test
    fun renomearUmaDisciplinaNaoTocaNasOcorrencias() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }
        val antes = occurrences()

        repository.saveSubject(macro.copy(name = "Macro II")).getOrThrow()

        // O nome novo é resolvido na leitura pela disciplina atual; nenhuma linha é reescrita.
        assertEquals(antes, occurrences())
        assertEquals("Macro II", config().subjects.first { it.id == macro.id }.name)
    }

    @Test
    fun umaDisciplinaComNomeVazioEhRecusada() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }

        val result = repository.saveSubject(macro.copy(name = "   "))

        assertTrue(result.isFailure)
        assertEquals("Programação Mobile II", config().subjects.first { it.id == macro.id }.name)
    }

    @Test
    fun faltasPorAusenciaZeroEhRecusado() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }

        val result = repository.saveSubject(macro.copy(absenceUnits = 0))

        assertTrue(result.isFailure)
        assertEquals(2, config().subjects.first { it.id == macro.id }.absenceUnits)
    }

    // --- Acompanhar a partir de (CONF-05) ---

    @Test
    fun adiarOAcompanhamentoApagaSoAsPendentesAnteriores() = runTest {
        startSemester()
        val respondida = occurrences().first { it.date < week3Monday }
        repository.answer(respondida.id, Attendance.ABSENT).getOrThrow()

        repository.setTrackingStart(week3Monday).getOrThrow()

        val anteriores = occurrences().filter { it.date < week3Monday }
        assertEquals(1, anteriores.size)
        assertEquals(respondida.id, anteriores.single().id)
        assertEquals(Attendance.ABSENT, anteriores.single().answer)
    }

    @Test
    fun aulaRespondidaAntesDoAcompanhamentoContinuaContando() = runTest {
        startSemester()
        val macro = config().subjects.first { it.name == "Programação Mobile II" }
        val aula = occurrences().first { it.subjectId == macro.id && it.date < week3Monday }
        repository.answer(aula.id, Attendance.ABSENT).getOrThrow()

        repository.setTrackingStart(week3Monday).getOrThrow()

        assertEquals(2, totalFor(macro.id))
    }

    @Test
    fun voltarOAcompanhamentoRecriaAsAulasDoIntervaloDescoberto() = runTest {
        startSemester()
        repository.setTrackingStart(week3Monday).getOrThrow()
        val reduzido = occurrences().size

        repository.setTrackingStart(start).getOrThrow()

        assertTrue(occurrences().size > reduzido)
        assertEquals(start, config().semester.trackingStart)
    }

    @Test
    fun umAcompanhamentoForaDoSemestreEhRecusado() = runTest {
        startSemester()
        val antes = occurrences()

        val result = repository.setTrackingStart(end.plusDays(1))

        assertTrue(result.isFailure)
        assertEquals(antes, occurrences())
        assertEquals(start, config().semester.trackingStart)
    }

    private suspend fun totalFor(subjectId: String): Int =
        AbsenceCalculator.statuses(config().subjects, occurrences())
            .first { it.subject.id == subjectId }
            .totalAbsences

    @Test
    fun editarUmHorarioInexistenteFalhaSemEscrever() = runTest {
        startSemester()
        val antes = occurrences()

        val result = repository.removeSlot("nao-existe", week3Monday)

        assertTrue(result.isFailure)
        assertEquals(antes, occurrences())
        assertNull(config().slots.firstOrNull { it.id == "nao-existe" })
    }
}
