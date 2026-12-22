package com.example.drivingassistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PendingWarningEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun pendingWarningDao(): PendingWarningDao

    companion object {

        /**
         * Bỏ vị trí và confidence của cảnh báo chờ gửi. SQLite trên máy cũ chưa có
         * DROP COLUMN nên phải tạo lại bảng; cảnh báo đang chờ được chép sang.
         */
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE `pending_warnings_new` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`tripId` INTEGER NOT NULL, " +
                            "`warningType` TEXT NOT NULL, " +
                            "`severity` TEXT NOT NULL, " +
                            "`message` TEXT, " +
                            "`speedKmh` REAL, " +
                            "`detailsJson` TEXT, " +
                            "`occurredAt` TEXT NOT NULL, " +
                            "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO `pending_warnings_new` " +
                            "(id, tripId, warningType, severity, message, speedKmh, " +
                            "detailsJson, occurredAt, createdAt) " +
                            "SELECT id, tripId, warningType, severity, message, speedKmh, " +
                            "detailsJson, occurredAt, createdAt FROM `pending_warnings`"
                )
                db.execSQL("DROP TABLE `pending_warnings`")
                db.execSQL("ALTER TABLE `pending_warnings_new` RENAME TO `pending_warnings`")
            }
        }

        /** Lưu lại vị trí của cảnh báo chờ gửi. */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pending_warnings` ADD COLUMN `latitude` REAL")
                db.execSQL("ALTER TABLE `pending_warnings` ADD COLUMN `longitude` REAL")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(
            context: Context
        ): AppDatabase {

            return INSTANCE
                ?: synchronized(this) {

                    val instance =
                        Room.databaseBuilder(
                            context.applicationContext,
                            AppDatabase::class.java,
                            "driving_assistant_local.db"
                        )
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                            .build()

                    INSTANCE = instance

                    instance
                }
        }
    }
}