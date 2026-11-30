package app.frequencia.tracker.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * O semestre em vigor. Há no máximo uma linha, fixada em [SINGLETON_ID], porque a v1 acompanha um
 * único semestre por vez. Arquivar semestres anteriores é um requisito da v2.
 */
@Entity(tableName = "semester")
data class SemesterEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val startDate: String,
    val endDate: String,
    val trackingStart: String,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(tableName = "subject")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val absenceLimit: Int,
    val absenceUnits: Int,
    val initialAbsenceBalance: Int,
)

@Entity(
    tableName = "schedule_slot",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("subjectId")],
)
data class ScheduleSlotEntity(
    @PrimaryKey val id: String,
    val subjectId: String,
    /** [java.time.DayOfWeek.getValue]: segunda = 1 … domingo = 7. */
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val active: Boolean,
    val effectiveFrom: String?,
)

/**
 * Uma aula esperada em uma data concreta.
 *
 * O índice único em `(slotId, classDate)` é a barreira que garante AULA-01 e AULA-02: mesmo que a
 * reconciliação rode várias vezes, ou duas vezes ao mesmo tempo, o banco recusa a segunda linha. A
 * unicidade é responsabilidade do SQLite, não de uma verificação em Kotlin que poderia perder uma
 * corrida entre ler e inserir.
 *
 * As colunas [subjectName], [startTime], [endTime] e [absenceUnits] são snapshots do momento da
 * criação e nunca são reescritas por uma reconciliação posterior.
 */
@Entity(
    tableName = "class_occurrence",
    foreignKeys = [
        ForeignKey(
            entity = ScheduleSlotEntity::class,
            parentColumns = ["id"],
            childColumns = ["slotId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["slotId", "classDate"], unique = true),
        Index("subjectId"),
        Index("classDate"),
    ],
)
data class ClassOccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slotId: String,
    val subjectId: String,
    val classDate: String,
    val subjectName: String,
    val startTime: String,
    val endTime: String,
    val absenceUnits: Int,
    /** `null` enquanto a aula estiver pendente. Nunca preenchido automaticamente (FREQ-03). */
    val answerCode: String?,
    val answeredAt: Long?,
)
