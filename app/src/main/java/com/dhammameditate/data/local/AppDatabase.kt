package com.dhammameditate.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        SessionEntity::class,
        SessionTrackEntity::class,
        TrackTagEntity::class,
        TrackTagCrossRef::class,
        PracticeLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun sessionDao(): SessionDao
    abstract fun trackTagDao(): TrackTagDao
    abstract fun practiceLogDao(): PracticeLogDao

    companion object {
        private const val DB_NAME = "dhamma_meditate.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sessions` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `target_duration_ms` INTEGER NOT NULL,
                        `created_at_epoch_ms` INTEGER NOT NULL,
                        `updated_at_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `session_tracks` (
                        `id` TEXT NOT NULL,
                        `session_id` TEXT NOT NULL,
                        `track_id` TEXT NOT NULL,
                        `zone` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`session_id`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`track_id`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_session_tracks_session_id` ON `session_tracks` (`session_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_session_tracks_track_id` ON `session_tracks` (`track_id`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_session_tracks_session_id_zone_position` ON `session_tracks` (`session_id`, `zone`, `position`)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_tags` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `normalized_name` TEXT NOT NULL,
                        `created_at_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_track_tags_normalized_name` ON `track_tags` (`normalized_name`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_tag_cross_ref` (
                        `track_id` TEXT NOT NULL,
                        `tag_id` TEXT NOT NULL,
                        PRIMARY KEY(`track_id`, `tag_id`),
                        FOREIGN KEY(`track_id`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`tag_id`) REFERENCES `track_tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_tag_cross_ref_track_id` ON `track_tag_cross_ref` (`track_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_tag_cross_ref_tag_id` ON `track_tag_cross_ref` (`tag_id`)"
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `practice_log` (
                        `id` TEXT NOT NULL,
                        `session_name` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `duration_ms` INTEGER NOT NULL,
                        `completed_at_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_practice_log_completed_at_epoch_ms` ON `practice_log` (`completed_at_epoch_ms`)"
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}
