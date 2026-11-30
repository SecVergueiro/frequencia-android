package app.frequencia.tracker.data.repository

import androidx.room.withTransaction
import app.frequencia.tracker.data.db.AcademicDatabase
import app.frequencia.tracker.data.db.toDomain
import app.frequencia.tracker.data.db.toEntity
import app.frequencia.tracker.domain.AcademicConfiguration
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.CanonicalAcademicDefaults
import app.frequencia.tracker.domain.ClassOccurrence
import app.frequencia.tracker.domain.OccurrenceGenerator
import app.frequencia.tracker.domain.ScheduleSlot
import app.frequencia.tracker.domain.Semester
import app.frequencia.tracker.domain.Subject
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Falha de domínio previsível, apresentável à usuária sem expor detalhes de banco. */
sealed class AcademicError(message: String) : Exception(message) {
    data object InvalidSemesterRange : AcademicError("O fim do semestre deve ser depois do início.")
    data object NoSemester : AcademicError("Nenhum semestre configurado.")
    data object EffectiveDateOutsideSemester :
        AcademicError("Escolha uma data dentro do período do semestre.")
    data object InvalidSlotTimes : AcademicError("O horário final deve ser depois do inicial.")
    data object InvalidSubject : AcademicError("Confira os dados da disciplina.")
    data object UnknownSlot : AcademicError("Este horário não existe mais.")
}

class AcademicRepository(
    private val database: AcademicDatabase,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    private val dao = database.academicDao()

    fun observeConfiguration(): Flow<AcademicConfiguration?> = combine(
        dao.observeSemester(),
        dao.observeSubjects(),
        dao.observeSlots(),
    ) { semester, subjects, slots ->
        semester?.let {
            AcademicConfiguration(
                semester = it.toDomain(),
                subjects = subjects.map { subject -> subject.toDomain() },
                slots = slots.map { slot -> slot.toDomain() },
            )
        }
    }

    fun observeOccurrences(): Flow<List<ClassOccurrence>> =
        dao.observeOccurrences().map { rows -> rows.map { it.toDomain() } }

    fun today(): LocalDate = LocalDate.now(clock)

    /**
     * Grava o semestre com a grade canônica e materializa as aulas esperadas.
     *
     * Tudo acontece em uma transação: ou a usuária termina com um semestre completo e utilizável, ou
     * o banco continua exatamente como estava. Um estado intermediário — semestre sem disciplinas,
     * ou disciplinas sem horários — não é observável.
     */
    suspend fun startSemester(start: LocalDate, end: LocalDate): Result<Unit> = runCatching {
        if (end < start) throw AcademicError.InvalidSemesterRange

        database.withTransaction {
            dao.upsertSubjects(CanonicalAcademicDefaults.subjects.map { it.toEntity() })
            dao.upsertSlots(CanonicalAcademicDefaults.slots.map { it.toEntity() })
            dao.upsertSemester(
                // Sem acompanhamento retroativo na v1: o semestre ainda não começou, então a data
                // inicial coincide com a de início. CONF-05 a torna editável na Fase 2.
                Semester(startDate = start, endDate = end, trackingStart = start).toEntity(),
            )
            materializeOccurrences()
        }
    }

    /**
     * Corrige o período do semestre depois de ele já ter sido configurado.
     *
     * Encolher o período apaga somente aulas futuras ainda sem resposta; uma aula já respondida
     * sobrevive mesmo se cair fora do novo período, porque ela de fato aconteceu. Esticar o período
     * materializa as aulas que passaram a existir.
     */
    suspend fun updateSemester(start: LocalDate, end: LocalDate): Result<Unit> = runCatching {
        if (end < start) throw AcademicError.InvalidSemesterRange

        database.withTransaction {
            val current = dao.findSemester()?.toDomain() ?: throw AcademicError.NoSemester
            dao.upsertSemester(
                Semester(
                    startDate = start,
                    endDate = end,
                    // O acompanhamento nunca pode começar fora do período; a Fase 2 o torna editável.
                    trackingStart = current.trackingStart.coerceIn(start, end),
                ).toEntity(),
            )
            dao.deleteUnansweredOutside(start.toString(), end.toString())
            materializeOccurrences()
        }
    }

    /**
     * Cria as ocorrências que ainda faltam, sem tocar nas existentes (AULA-02).
     *
     * Chamar isto repetidamente é seguro e barato: o índice único descarta o que já existe, de modo
     * que nenhuma resposta já registrada pode ser sobrescrita.
     */
    suspend fun reconcileOccurrences(): Result<Int> = runCatching {
        database.withTransaction { materializeOccurrences() }
    }

    private suspend fun materializeOccurrences(): Int {
        val semester = dao.findSemester()?.toDomain() ?: throw AcademicError.NoSemester
        val subjects = dao.findSubjects().map { it.toDomain() }
        val slots = dao.findSlots().map { it.toDomain() }

        val drafts = OccurrenceGenerator.expectedOccurrences(semester, subjects, slots)
        val inserted = dao.insertOccurrencesIgnoringExisting(drafts.map { it.toEntity() })
        return inserted.count { it != -1L }
    }

    /**
     * Salva uma disciplina editada.
     *
     * Nome, limite e saldo inicial são gravados e pronto: `AbsenceCalculator` lê os três da
     * disciplina atual, então o efeito é imediato e retroativo por construção.
     *
     * "Faltas por ausência" é diferente — ele está congelado no snapshot de cada ocorrência. Quando
     * muda, todas as aulas da disciplina são reescritas, inclusive as já respondidas. Ver
     * [app.frequencia.tracker.data.db.AcademicDao.rewriteAbsenceUnits] para o porquê. Esta é a
     * única exceção ao princípio de não reescrever o passado, e é deliberada: quem pede a mudança é
     * a usuária, dizendo que a regra sempre esteve errada.
     */
    suspend fun saveSubject(subject: Subject): Result<Unit> = runCatching {
        if (subject.name.isBlank() ||
            subject.absenceLimit < 0 ||
            subject.initialAbsenceBalance < 0 ||
            subject.absenceUnits <= 0
        ) {
            throw AcademicError.InvalidSubject
        }

        database.withTransaction {
            val previous = dao.findSubject(subject.id)?.toDomain()
            dao.upsertSubjects(listOf(subject.toEntity()))
            if (previous != null && previous.absenceUnits != subject.absenceUnits) {
                dao.rewriteAbsenceUnits(subject.id, subject.absenceUnits)
            }
        }
    }

    /**
     * Cria ou edita um horário, valendo a partir de [effectiveFrom].
     *
     * As aulas anteriores à data de vigência e todas as já respondidas ficam intactas; só as
     * futuras sem resposta são apagadas e refeitas com a definição nova (AULA-03).
     *
     * Se uma aula respondida cair dentro da janela recalculada, o índice único `(slotId, classDate)`
     * combinado ao `INSERT OR IGNORE` impede que a versão nova a substitua. Não é preciso pular
     * datas respondidas em Kotlin — o banco já faz isso.
     */
    suspend fun saveSlot(slot: ScheduleSlot, effectiveFrom: LocalDate): Result<Unit> = runCatching {
        if (!slot.startTime.isBefore(slot.endTime)) throw AcademicError.InvalidSlotTimes

        database.withTransaction {
            requireEffectiveDateInSemester(effectiveFrom)
            dao.upsertSlots(listOf(slot.copy(effectiveFrom = effectiveFrom).toEntity()))
            dao.deleteUnansweredForSlotFrom(slot.id, effectiveFrom.toString())
            materializeOccurrences()
        }
    }

    /**
     * Remove um horário da grade a partir de [effectiveFrom].
     *
     * A remoção é lógica, `active = false`, e nunca um `DELETE`. A chave estrangeira das ocorrências
     * é `RESTRICT`, então apagar a linha falharia assim que existisse uma única aula ligada a ela —
     * o que acontece já na primeira semana. O gerador ignora horário inativo, então nada é recriado.
     */
    suspend fun removeSlot(slotId: String, effectiveFrom: LocalDate): Result<Unit> = runCatching {
        database.withTransaction {
            requireEffectiveDateInSemester(effectiveFrom)
            val slot = dao.findSlot(slotId)?.toDomain() ?: throw AcademicError.UnknownSlot
            dao.upsertSlots(listOf(slot.copy(active = false).toEntity()))
            dao.deleteUnansweredForSlotFrom(slotId, effectiveFrom.toString())
        }
    }

    /**
     * Move a data a partir da qual o aplicativo cobra presença (CONF-05).
     *
     * Aulas anteriores ainda sem resposta são descartadas — elas nunca deveriam ter existido. Aulas
     * anteriores já respondidas permanecem e continuam somando: apagar respostas que a usuária deu
     * faria os totais caírem em silêncio. Faltas de antes do acompanhamento têm lugar próprio, que
     * é o saldo inicial da disciplina.
     */
    suspend fun setTrackingStart(date: LocalDate): Result<Unit> = runCatching {
        database.withTransaction {
            val current = dao.findSemester()?.toDomain() ?: throw AcademicError.NoSemester
            if (date < current.startDate || date > current.endDate) {
                throw AcademicError.EffectiveDateOutsideSemester
            }
            dao.upsertSemester(current.copy(trackingStart = date).toEntity())
            dao.deleteUnansweredOutside(date.toString(), current.endDate.toString())
            materializeOccurrences()
        }
    }

    private suspend fun requireEffectiveDateInSemester(date: LocalDate) {
        val semester = dao.findSemester()?.toDomain() ?: throw AcademicError.NoSemester
        if (date < semester.startDate || date > semester.endDate) {
            throw AcademicError.EffectiveDateOutsideSemester
        }
    }

    /**
     * Registra ou corrige a resposta de uma aula.
     *
     * Passar `null` devolve a aula para o estado pendente, o que permite desfazer um toque errado
     * sem inventar um quarto valor de resposta.
     */
    suspend fun answer(occurrenceId: Long, attendance: Attendance?): Result<Unit> = runCatching {
        dao.updateAnswer(
            id = occurrenceId,
            answerCode = attendance?.name,
            answeredAt = attendance?.let { clock.millis() },
        )
    }
}
