package app.frequencia.tracker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SemesterEntity::class,
        SubjectEntity::class,
        ScheduleSlotEntity::class,
        ClassOccurrenceEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AcademicDatabase : RoomDatabase() {

    abstract fun academicDao(): AcademicDao

    companion object {
        const val NAME = "frequencia.db"

        fun build(context: Context): AcademicDatabase =
            Room.databaseBuilder(context, AcademicDatabase::class.java, NAME)
                // As chaves estrangeiras são declaradas RESTRICT; sem esta chamada o SQLite as
                // ignora silenciosamente e uma disciplina removida deixaria ocorrências órfãs.
                .addCallback(EnableForeignKeys)
                .build()

        /**
         * Banco em memória com as mesmas garantias do banco real.
         *
         * Existe para que os testes não construam um banco com as chaves estrangeiras desligadas —
         * um teste que afirma algo sobre `RESTRICT` sem este callback prova exatamente o contrário
         * do que promete, e passaria em silêncio.
         */
        fun buildInMemory(context: Context): AcademicDatabase =
            Room.inMemoryDatabaseBuilder(context, AcademicDatabase::class.java)
                .addCallback(EnableForeignKeys)
                .build()
    }

    private object EnableForeignKeys : Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            db.execSQL("PRAGMA foreign_keys = ON")
        }
    }
}
