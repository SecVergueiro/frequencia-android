package app.frequencia.tracker

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.frequencia.tracker.data.db.AcademicDatabase
import app.frequencia.tracker.data.repository.AcademicRepository
import app.frequencia.tracker.domain.AbsenceCalculator
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.RiskLevel
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Prova as garantias do ledger contra um banco Room real.
 *
 * Estas asserções não valeriam contra um repositório falso: o que está sendo verificado é que o
 * índice único do SQLite — e não uma checagem em Kotlin — impede aulas duplicadas.
 */
@RunWith(AndroidJUnit4::class)
class OccurrenceLedgerTest {

    private lateinit var database: AcademicDatabase
    private lateinit var repository: AcademicRepository

    // Segunda a domingo: duas semanas cheias da grade canônica.
    private val start = LocalDate.of(2026, 8, 3)
    private val end = LocalDate.of(2026, 8, 16)

    @Before
    fun setUp() {
        database = AcademicDatabase.buildInMemory(ApplicationProvider.getApplicationContext())
        repository = AcademicRepository(database)
    }

    @After
    fun tearDown() = database.close()

    private suspend fun occurrences() = repository.observeOccurrences().first()

    @Test
    fun iniciarSemestreCriaAsAulasDaGradeCanonica() = runTest {
        repository.startSemester(start, end).getOrThrow()

        // Dez aulas por semana, duas semanas.
        assertEquals(20, occurrences().size)
        assertTrue(occurrences().all { it.isPending })
    }

    @Test
    fun reconciliarRepetidamenteNaoDuplicaAulas() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val original = occurrences()

        repeat(5) { repository.reconcileOccurrences().getOrThrow() }

        assertEquals(original.size, occurrences().size)
        assertEquals(original.map { it.slotId to it.date }, occurrences().map { it.slotId to it.date })
    }

    @Test
    fun reconciliarNaoApagaRespostaJaRegistrada() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val target = occurrences().first()
        repository.answer(target.id, Attendance.ABSENT).getOrThrow()

        repository.reconcileOccurrences().getOrThrow()

        val reloaded = occurrences().first { it.id == target.id }
        assertEquals(Attendance.ABSENT, reloaded.answer)
        assertNotNull(reloaded.answeredAt)
        // O snapshot também permanece intacto.
        assertEquals(target.subjectName, reloaded.subjectName)
        assertEquals(target.absenceUnits, reloaded.absenceUnits)
    }

    @Test
    fun aChaveUnicaEhSlotMaisData() = runTest {
        repository.startSemester(start, end).getOrThrow()

        val keys = occurrences().map { it.slotId to it.date }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun corrigirUmaRespostaAtualizaOTotalImediatamente() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val config = repository.observeConfiguration().first()!!
        val aula = occurrences().first()

        repository.answer(aula.id, Attendance.ABSENT).getOrThrow()
        val depoisDaFalta = AbsenceCalculator
            .statuses(config.subjects, occurrences())
            .first { it.subject.id == aula.subjectId }
        assertEquals(2, depoisDaFalta.totalAbsences)

        // A usuária percebe que na verdade compareceu.
        repository.answer(aula.id, Attendance.PRESENT).getOrThrow()
        val depoisDaCorrecao = AbsenceCalculator
            .statuses(config.subjects, occurrences())
            .first { it.subject.id == aula.subjectId }
        assertEquals(0, depoisDaCorrecao.totalAbsences)
    }

    @Test
    fun desfazerUmaRespostaDevolveAAulaParaPendente() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val aula = occurrences().first()
        repository.answer(aula.id, Attendance.ABSENT).getOrThrow()

        repository.answer(aula.id, null).getOrThrow()

        val reloaded = occurrences().first { it.id == aula.id }
        assertNull(reloaded.answer)
        assertNull(reloaded.answeredAt)
        assertTrue(reloaded.isPending)
    }

    @Test
    fun oCaso14Mais2Igual16SobreOLimite15() = runTest {
        repository.startSemester(start, LocalDate.of(2026, 12, 18)).getOrThrow()
        val config = repository.observeConfiguration().first()!!
        val macro = config.subjects.first { it.name == "Programação Mobile II" }

        // Sete ausências de duas unidades levam a disciplina a 14 faltas.
        occurrences().filter { it.subjectId == macro.id }.take(7).forEach {
            repository.answer(it.id, Attendance.ABSENT).getOrThrow()
        }

        val status = AbsenceCalculator.statuses(config.subjects, occurrences())
            .first { it.subject.id == macro.id }

        assertEquals(14, status.totalAbsences)
        assertEquals(15, status.limit)
        assertEquals(0, status.classesCanStillMiss)
        assertEquals(16, status.totalAfterOneMoreAbsence)
        assertTrue(status.wouldExceedLimit)
        assertEquals(RiskLevel.AT_LIMIT, status.risk)
    }

    @Test
    fun aulasPendentesNuncaViramFalta() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val config = repository.observeConfiguration().first()!!

        // Ninguém responde nada e o app reconcilia várias vezes.
        repeat(3) { repository.reconcileOccurrences().getOrThrow() }

        val statuses = AbsenceCalculator.statuses(config.subjects, occurrences())
        assertTrue(statuses.all { it.totalAbsences == 0 })
    }

    @Test
    fun aConfiguracaoSobreviveAReaberturaDoBanco() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val aula = occurrences().first()
        repository.answer(aula.id, Attendance.ABSENT).getOrThrow()

        // Um novo repositório sobre o mesmo banco representa o app sendo reaberto.
        val reaberto = AcademicRepository(database)

        val config = reaberto.observeConfiguration().first()
        assertNotNull(config)
        assertEquals(start, config!!.semester.startDate)
        assertEquals(5, config.subjects.size)
        assertEquals(10, config.slots.size)
        assertEquals(
            Attendance.ABSENT,
            reaberto.observeOccurrences().first().first { it.id == aula.id }.answer,
        )
    }

    @Test
    fun umSemestreInvertidoNaoEscreveNada() = runTest {
        val result = repository.startSemester(end, start)

        assertTrue(result.isFailure)
        assertNull(repository.observeConfiguration().first())
        assertTrue(occurrences().isEmpty())
    }

    @Test
    fun esticarOSemestreCriaAsAulasQuePassaramAExistir() = runTest {
        repository.startSemester(start, end).getOrThrow()
        assertEquals(20, occurrences().size)

        repository.updateSemester(start, end.plusWeeks(1)).getOrThrow()

        assertEquals(30, occurrences().size)
    }

    @Test
    fun encurtarOSemestreRemoveAulasFuturasSemResposta() = runTest {
        repository.startSemester(start, end).getOrThrow()

        repository.updateSemester(start, start.plusDays(6)).getOrThrow()

        assertEquals(10, occurrences().size)
        assertTrue(occurrences().all { it.date <= start.plusDays(6) })
    }

    @Test
    fun encurtarOSemestrePreservaAulaJaRespondidaQueFicouDeFora() = runTest {
        repository.startSemester(start, end).getOrThrow()
        // Uma aula da segunda semana, que o novo fim do semestre vai excluir.
        val fora = occurrences().first { it.date > start.plusDays(6) }
        repository.answer(fora.id, Attendance.ABSENT).getOrThrow()

        repository.updateSemester(start, start.plusDays(6)).getOrThrow()

        // Ela aconteceu e foi respondida; corrigir a configuração não apaga o passado.
        val mantida = occurrences().firstOrNull { it.id == fora.id }
        assertNotNull(mantida)
        assertEquals(Attendance.ABSENT, mantida!!.answer)
    }

    @Test
    fun corrigirOInicioDoSemestreRemateralizaAsAulasCertas() = runTest {
        repository.startSemester(start, end).getOrThrow()

        // A usuária percebe que errou: o semestre começa uma semana depois.
        repository.updateSemester(start.plusWeeks(1), end).getOrThrow()

        assertEquals(10, occurrences().size)
        assertTrue(occurrences().all { it.date >= start.plusWeeks(1) })
    }

    @Test
    fun editarOSemestreComPeriodoInvertidoNaoMudaNada() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val antes = occurrences()

        val result = repository.updateSemester(end, start)

        assertTrue(result.isFailure)
        assertEquals(antes.size, occurrences().size)
        assertEquals(start, repository.observeConfiguration().first()!!.semester.startDate)
    }

    @Test
    fun editarOSemestreNaoDuplicaAulasExistentes() = runTest {
        repository.startSemester(start, end).getOrThrow()
        val antes = occurrences().map { it.slotId to it.date }

        repository.updateSemester(start, end).getOrThrow()

        assertEquals(antes, occurrences().map { it.slotId to it.date })
    }
}
