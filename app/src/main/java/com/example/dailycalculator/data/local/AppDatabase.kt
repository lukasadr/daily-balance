package com.example.dailycalculator.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.dailycalculator.data.local.dao.FinanceDao
import com.example.dailycalculator.data.local.entity.*

@Database(entities = [Account::class, Category::class, FinancialTransaction::class, SpendingSettings::class, DailyTarget::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() { abstract fun financeDao(): FinanceDao }
