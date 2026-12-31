package com.example.dailycalculator

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.example.dailycalculator.data.local.AppDatabase
import com.example.dailycalculator.data.local.entity.*
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MigrationTest {
    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

    /** Builds a real version 1 database from its exported schema, then lets Room upgrade and validate it. */
    @Test fun version1DataSurvivesTheUpgrade() {
        val context = RuntimeEnvironment.getApplication()
        val file = context.getDatabasePath("upgrade.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/com.example.dailycalculator.data.local.AppDatabase/1.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema.getJSONArray("entities").objects().forEach { entity ->
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                entity.optJSONArray("indices")?.objects()?.forEach { db.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", table)) }
            }
            schema.getJSONArray("setupQueries").let { queries -> repeat(queries.length()) { db.execSQL(queries.getString(it)) } }
            db.execSQL("INSERT INTO Account VALUES (1, 'Cash', 500, '', 'icon', 1)")
            db.execSQL("INSERT INTO FinancialTransaction (id, accountId, categoryId, type, amount, description, transactionDate, createdAt, updatedAt) VALUES (4, 1, NULL, 'EXPENSE', 70, 'Lunch', 20000, 2, 3)")
            db.version = 1
        }
        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, "upgrade.db").addMigrations(AppDatabase.MIGRATION_1_2).build()
        try { runBlocking {
            assertEquals(listOf(Account(1, "Cash", 500, "", "icon", 1)), upgraded.financeDao().allAccounts())
            assertEquals(listOf(FinancialTransaction(4, 1, null, TransactionType.EXPENSE, 70, "Lunch", 20_000, 2, 3, null, true)), upgraded.financeDao().allTransactions())
        } } finally { upgraded.close() }
    }
}
