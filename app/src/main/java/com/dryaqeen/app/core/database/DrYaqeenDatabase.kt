package com.dryaqeen.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserSettingsEntity::class,
        AcademicYearEntity::class,
        SubjectEntity::class,
        FolderEntity::class,
        DocumentEntity::class,
        DocumentPageEntity::class,
        AnnotationEntity::class,
        InkStrokeEntity::class,
        SideMarginEntity::class,
        AudioRecordingEntity::class,
        AudioAnchorEntity::class,
        AiExplanationEntity::class,
        MedicalDiagramEntity::class,
        SummaryEntity::class,
        FlashcardEntity::class,
        ReviewScheduleEntity::class,
        McqQuestionEntity::class,
        MedicalDictionaryEntity::class,
        RecentFileEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class DrYaqeenDatabase : RoomDatabase() {
    abstract fun settingsDao(): SettingsDao
    abstract fun libraryDao(): LibraryDao
    abstract fun readerDao(): ReaderDao
    abstract fun aiDao(): AiDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun dictionaryDao(): DictionaryDao

    companion object {
        const val DATABASE_NAME = "dr_yaqeen.db"

        /**
         * Explicit migration registry so future schema bumps preserve all student notes
         * and never fall back to destructive wipe.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            // Example ready for schema v2 additions:
            // object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) { ... } }
        )

        /**
         * Ensures SQLite foreign keys and WAL journal mode are active for durability
         * against sudden power loss or process termination.
         */
        val DURABILITY_CALLBACK = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.setForeignKeyConstraintsEnabled(true)
                db.enableWriteAheadLogging()
            }
        }
    }
}
