package com.example.dailycalculator.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.dailycalculator.data.local.dao.FinanceDao
import com.example.dailycalculator.data.local.entity.*

@Database(entities = [Account::class, Category::class, FinancialTransaction::class, SpendingSettings::class, DailyTarget::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        /** Adds transfers and expenses that do not count toward the allowance. Existing rows keep their meaning. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FinancialTransaction ADD COLUMN toAccountId INTEGER REFERENCES Account(id) ON UPDATE NO ACTION ON DELETE RESTRICT")
                db.execSQL("ALTER TABLE FinancialTransaction ADD COLUMN countsTowardAllowance INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_FinancialTransaction_toAccountId ON FinancialTransaction (toAccountId)")
            }
        }
    }
}
