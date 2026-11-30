package app.frequencia.tracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademicDao {

    @Query("SELECT * FROM semester WHERE id = :id")
    fun observeSemester(id: Int = SemesterEntity.SINGLETON_ID): Flow<SemesterEntity?>

    @Query("SELECT * FROM semester WHERE id = :id")
    suspend fun findSemester(id: Int = SemesterEntity.SINGLETON_ID): SemesterEntity?

    @Upsert
    suspend fun upsertSemester(semester: SemesterEntity)

    @Query("SELECT * FROM subject ORDER BY name")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subject")
    suspend fun findSubjects(): List<SubjectEntity>

    @Upsert
    suspend fun upsertSubjects(subjects: List<SubjectEntity>)

    @Query("SELECT * FROM schedule_slot ORDER BY dayOfWeek, startTime, id")
    fun observeSlots(): Flow<List<ScheduleSlotEntity>>

    @Query("SELECT * FROM schedule_slot")
    suspend fun findSlots(): List<ScheduleSlotEntity>

    @Upsert
    suspend fun upsertSlots(slots: List<ScheduleSlotEntity>)

    @Query("SELECT * FROM class_occurrence ORDER BY classDate, startTime, slotId")
    fun observeOccurrences(): Flow<List<ClassOccurrenceEntity>>

    @Query("SELECT COUNT(*) FROM class_occurrence")
    suspend fun countOccurrences(): Int

    /**
     * Insere apenas as ocorrências que ainda não existem.
     *
     * [OnConflictStrategy.IGNORE] combinado ao índice único é o que torna a reconciliação segura:
     * uma linha já existente é descartada silenciosamente em vez de substituída. `REPLACE` apagaria
     * a resposta já registrada pela usuária, que é exatamente o dado que não pode ser perdido.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrencesIgnoringExisting(occurrences: List<ClassOccurrenceEntity>): List<Long>

    @Query("UPDATE class_occurrence SET answerCode = :answerCode, answeredAt = :answeredAt WHERE id = :id")
    suspend fun updateAnswer(id: Long, answerCode: String?, answeredAt: Long?)

    /**
     * Remove aulas que deixaram de existir depois de o período do semestre encolher.
     *
     * A condição `answerCode IS NULL` é o que protege o histórico: uma aula que a usuária já
     * respondeu permanece mesmo que a nova data de fim a deixe fora do período. Ela aconteceu, e o
     * aplicativo não reescreve o passado por causa de uma correção de configuração.
     */
    @Query(
        "DELETE FROM class_occurrence " +
            "WHERE answerCode IS NULL AND (classDate < :startDate OR classDate > :endDate)",
    )
    suspend fun deleteUnansweredOutside(startDate: String, endDate: String): Int

    /**
     * Apaga as aulas de um horário a partir da data de vigência, poupando as respondidas.
     *
     * O `answerCode IS NULL` fica no SQL, dentro da transação, e não em um filtro em Kotlin seguido
     * de exclusão por id: entre ler os ids e apagá-los, uma resposta poderia ser gravada e seria
     * perdida.
     */
    @Query(
        "DELETE FROM class_occurrence " +
            "WHERE slotId = :slotId AND answerCode IS NULL AND classDate >= :fromDate",
    )
    suspend fun deleteUnansweredForSlotFrom(slotId: String, fromDate: String): Int

    /**
     * Reescreve o peso da falta em todas as aulas de uma disciplina, inclusive as já respondidas.
     *
     * É a única escrita do aplicativo que altera um snapshot de ocorrência respondida, e existe
     * porque "faltas por ausência" descreve **como a faculdade conta**, não uma aula específica. Se
     * a usuária muda esse número, o valor anterior estava errado desde o começo — aplicar só daqui
     * para frente deixaria o total sem corresponder nem à regra velha nem à nova.
     *
     * Só é alcançável por [app.frequencia.tracker.data.repository.AcademicRepository.saveSubject],
     * que exige confirmação explícita na interface mostrando o total resultante.
     */
    @Query("UPDATE class_occurrence SET absenceUnits = :units WHERE subjectId = :subjectId")
    suspend fun rewriteAbsenceUnits(subjectId: String, units: Int): Int

    @Query("SELECT * FROM subject WHERE id = :id")
    suspend fun findSubject(id: String): SubjectEntity?

    @Query("SELECT * FROM schedule_slot WHERE id = :id")
    suspend fun findSlot(id: String): ScheduleSlotEntity?

    @Query("SELECT * FROM class_occurrence WHERE id = :id")
    suspend fun findOccurrence(id: Long): ClassOccurrenceEntity?
}
