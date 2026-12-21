package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.EqubCashier
import com.example.data.model.EqubMember
import com.example.data.model.PaymentLog

@Database(
    entities = [EqubMember::class, EqubCashier::class, PaymentLog::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(EqubConverters::class)
abstract class EqubDatabase : RoomDatabase() {
    abstract fun memberDao(): MemberDao
    abstract fun cashierDao(): CashierDao
    abstract fun paymentLogDao(): PaymentLogDao

    companion object {
        @Volatile
        private var INSTANCE: EqubDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE members ADD COLUMN dayTimestamps TEXT NOT NULL DEFAULT '{}'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE members ADD COLUMN cycleStartMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cashiers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `pinHash` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_cashiers_username` ON `cashiers` (`username`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payment_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `memberDbId` INTEGER NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `memberName` TEXT NOT NULL,
                        `day` INTEGER NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `collectorName` TEXT NOT NULL,
                        `collectorUsername` TEXT NOT NULL,
                        `collectorRole` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): EqubDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EqubDatabase::class.java,
                    "raay_equb_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
