package com.example.dailycalculator

import android.app.Application
import androidx.room.Room
import com.example.dailycalculator.data.PreferencesStore
import com.example.dailycalculator.data.local.AppDatabase
import com.example.dailycalculator.data.repository.FinanceRepository

class ExpenseApplication : Application() {
    lateinit var repository: FinanceRepository
        private set
    override fun onCreate() {
        super.onCreate()
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "daily_balance.db")
            .addMigrations(AppDatabase.MIGRATION_1_2).build()
        repository = FinanceRepository(db, db.financeDao(), PreferencesStore(this))
    }
}
