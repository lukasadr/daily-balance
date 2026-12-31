package com.example.dailycalculator.data

import com.example.dailycalculator.data.local.entity.*
import com.example.dailycalculator.domain.FinanceMath
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BackupData(
    val accounts: List<Account>, val categories: List<Category>, val transactions: List<FinancialTransaction>,
    val settings: SpendingSettings, val targets: List<DailyTarget>, val theme: String
)

/** Reads and writes the JSON backup. [decode] rejects the whole file if any part of it is invalid. */
object BackupCodec {
    /** 2 added transfers and expenses outside the allowance. Version 1 files can still be restored. */
    private const val FORMAT_VERSION = 2
    private const val MAX_BYTES = 20 * 1024 * 1024
    private val currencies = setOf("MGA", "USD", "EUR")
    private val themes = setOf("system", "light", "dark")
    private val dates = LocalDate.of(1900, 1, 1).toEpochDay()..LocalDate.of(2100, 12, 31).toEpochDay()

    fun encode(data: BackupData): String = JSONObject().apply {
        put("formatVersion", FORMAT_VERSION)
        put("accounts", array(data.accounts) { account ->
            put("id", account.id); put("name", account.name); put("initialBalance", account.initialBalance)
            put("description", account.description); put("icon", account.icon); put("createdAt", account.createdAt)
        })
        put("categories", array(data.categories) { category ->
            put("id", category.id); put("name", category.name); put("type", category.type.name)
            put("icon", category.icon); put("color", category.color)
        })
        put("transactions", array(data.transactions) { tx ->
            put("id", tx.id); put("accountId", tx.accountId); put("categoryId", tx.categoryId ?: JSONObject.NULL)
            put("type", tx.type.name); put("amount", tx.amount); put("description", tx.description)
            put("transactionDate", tx.transactionDate); put("createdAt", tx.createdAt); put("updatedAt", tx.updatedAt)
            put("toAccountId", tx.toAccountId ?: JSONObject.NULL); put("countsTowardAllowance", tx.countsTowardAllowance)
        })
        put("spendingSettings", JSONObject().apply {
            put("initialAllowance", data.settings.initialAllowance)
            put("allowanceStartDate", data.settings.allowanceStartDate); put("currency", data.settings.currency)
        })
        put("dailyTargets", array(data.targets) { target ->
            put("id", target.id); put("effectiveDate", target.effectiveDate); put("amount", target.amount)
        })
        put("theme", data.theme)
    }.toString(2)

    fun decode(json: String): BackupData {
        val root = try { JSONObject(json) } catch (e: JSONException) {
            throw IllegalArgumentException("This file is not a Daily Balance backup", e)
        }
        require(root.has("formatVersion")) { "This file is not a Daily Balance backup" }
        return try {
            val version = root.whole("formatVersion")
            require(version in 1..FORMAT_VERSION) { "This backup version is not supported" }
            parse(root, version).also(::validate)
        } catch (e: JSONException) {
            throw IllegalArgumentException("This backup is damaged or incomplete", e)
        }
    }

    fun read(input: InputStream): BackupData {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= MAX_BYTES) { "This file is too large to be a backup" }
            output.write(buffer, 0, count)
        }
        return decode(output.toString("UTF-8"))
    }

    private fun parse(root: JSONObject, version: Long): BackupData {
        val settings = root.getJSONObject("spendingSettings")
        return BackupData(
            accounts = root.rows("accounts") {
                Account(whole("id"), text("name"), whole("initialBalance"), text("description"), text("icon"), whole("createdAt"))
            },
            categories = root.rows("categories") {
                Category(whole("id"), text("name"), type(), text("icon"), whole("color"))
            },
            transactions = root.rows("transactions") {
                FinancialTransaction(
                    id = whole("id"), accountId = whole("accountId"),
                    categoryId = if (get("categoryId") == JSONObject.NULL) null else whole("categoryId"),
                    type = type(), amount = whole("amount"), description = text("description"),
                    transactionDate = whole("transactionDate"), createdAt = whole("createdAt"), updatedAt = whole("updatedAt"),
                    toAccountId = if (version < 2 || get("toAccountId") == JSONObject.NULL) null else whole("toAccountId"),
                    countsTowardAllowance = version < 2 || flag("countsTowardAllowance")
                )
            },
            settings = SpendingSettings(
                initialAllowance = settings.whole("initialAllowance"),
                allowanceStartDate = settings.whole("allowanceStartDate"), currency = settings.text("currency")
            ),
            targets = root.rows("dailyTargets") { DailyTarget(whole("id"), whole("effectiveDate"), whole("amount")) },
            theme = root.text("theme")
        )
    }

    private fun validate(data: BackupData) {
        requireIds(data.accounts.map { it.id })
        requireIds(data.categories.map { it.id })
        requireIds(data.transactions.map { it.id })
        requireIds(data.targets.map { it.id })
        data.accounts.forEach {
            require(it.name.isNotBlank()) { "The backup has an account without a name" }
            FinanceMath.requireAllowedAmount(it.initialBalance)
        }
        require(data.categories.all { it.name.isNotBlank() }) { "The backup has a category without a name" }
        requireUnique(data.categories.map { it.name to it.type }, "The backup has duplicate categories")
        data.transactions.forEach {
            FinanceMath.validateTransaction(it, data.accounts, data.categories)
            requireDate(it.transactionDate)
        }
        requireUnique(data.targets.map { it.effectiveDate }, "The backup has two daily targets for the same date")
        data.targets.forEach {
            require(it.amount >= 0) { "Daily target cannot be negative" }
            FinanceMath.requireAllowedAmount(it.amount)
            requireDate(it.effectiveDate)
        }
        FinanceMath.requireAllowedAmount(data.settings.initialAllowance)
        requireDate(data.settings.allowanceStartDate)
        require(data.settings.currency in currencies) { "The backup uses an unknown currency" }
        require(data.theme in themes) { "The backup uses an unknown theme" }
    }

    /** Room treats id 0 as "generate one", which would break the links between rows. */
    private fun requireIds(ids: List<Long>) {
        require(ids.all { it > 0 }) { "The backup has an invalid record id" }
        requireUnique(ids, "The backup has duplicate record ids")
    }
    private fun requireUnique(values: List<Any>, message: String) = require(values.toSet().size == values.size) { message }
    private fun requireDate(epochDay: Long) = require(epochDay in dates) { "The backup has an invalid date" }

    private fun <T> array(rows: List<T>, fill: JSONObject.(T) -> Unit) =
        JSONArray().apply { rows.forEach { row -> put(JSONObject().apply { fill(row) }) } }
    private fun <T> JSONObject.rows(key: String, read: JSONObject.() -> T): List<T> =
        getJSONArray(key).let { array -> List(array.length()) { array.getJSONObject(it).read() } }

    // Unlike getLong/getString these do not silently convert, e.g. 12.7 to 12.
    private fun JSONObject.whole(key: String): Long = when (val value = get(key)) {
        is Int -> value.toLong()
        is Long -> value
        else -> throw JSONException("$key is not a whole number")
    }
    private fun JSONObject.text(key: String): String = get(key) as? String ?: throw JSONException("$key is not text")
    private fun JSONObject.flag(key: String): Boolean = get(key) as? Boolean ?: throw JSONException("$key is not true or false")
    private fun JSONObject.type(): TransactionType = text("type").let { name ->
        TransactionType.entries.firstOrNull { it.name == name } ?: throw JSONException("Unknown type")
    }
}
