package app.budget.et

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteException
import app.budget.parser.Bank
import app.budget.parser.Category
import app.budget.parser.CategoryInfo
import app.budget.parser.Direction
import app.budget.parser.MessageReader
import app.budget.parser.Reading
import app.budget.parser.Senders
import app.budget.parser.Transaction
import java.security.MessageDigest
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class StoredMessage(
    val id: Long,
    val bank: Bank,
    val receivedAt: Long,
    val reading: Reading,
    /** Kept only while the message is not understood, so it can be read again after an update. */
    val body: String?,
    /** What the user said it was for, if they said so for this one alone. */
    val chosen: Category?,
)

/**
 * What was read from bank messages, in an encrypted file. It outlives the messages themselves, so
 * history stays when they are deleted. Codes, adverts and the text of understood messages are
 * never stored.
 */
class MessageDatabase(context: Context, name: String = "budget.db", private val readerVersion: Int = BuildConfig.VERSION_CODE) {
    private val helper: SQLiteOpenHelper by lazy {
        System.loadLibrary("sqlcipher")
        Helper(context.applicationContext, name, DatabaseKey(context.applicationContext, name).load())
    }

    /**
     * Adds messages that are not stored yet, and reads stored ones again if the app has been updated
     * since. Returns the messages that are neither transactions nor in need of review.
     */
    @Synchronized
    fun save(messages: List<BankMessage>): List<BankMessage> {
        val database = helper.writableDatabase
        val others = mutableListOf<BankMessage>()
        val stored = mutableMapOf<String, Pair<Int, Long>>()
        database.rawQuery("SELECT message_key, reader_version, received_at FROM message").use {
            while (it.moveToNext()) stored[it.getString(0)] = it.getInt(1) to it.getLong(2)
        }
        database.beginTransaction()
        try {
            messages.forEach { message ->
                val key = key(message)
                val (version, receivedAt) = stored[key] ?: (null to null)
                if (version == readerVersion) {
                    // The live receiver and the inbox can disagree by a moment; the inbox decides.
                    if (receivedAt != message.receivedAt && message.fromInbox) {
                        val time = ContentValues().apply { put("received_at", message.receivedAt) }
                        database.update("message", time, "message_key = ?", arrayOf(key))
                    }
                    return@forEach
                }
                val reading = MessageReader.read(message.bank, message.body)
                if (reading == Reading.NotATransaction) {
                    others += message
                    if (version != null) database.delete("message", "message_key = ?", arrayOf(key))
                    return@forEach
                }
                val values = values(message, key, reading)
                if (version == null) {
                    database.insertOrThrow("message", null, values)
                } else {
                    database.update("message", values, "message_key = ?", arrayOf(key))
                }
                stored[key] = readerVersion to message.receivedAt
            }
            rereadUnderstoodNow(database)
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        return others
    }

    /** Oldest first, only from senders that are still chosen. */
    @Synchronized
    fun load(senders: Map<Bank, Set<String>>): List<StoredMessage> {
        val messages = mutableListOf<StoredMessage>()
        helper.writableDatabase.rawQuery("SELECT * FROM message ORDER BY received_at, id").use { row ->
            while (row.moveToNext()) {
                val bank = Bank.entries.find { it.name == row.text("bank") } ?: continue
                if (senders[bank].orEmpty().none { Senders.matches(it, row.text("sender").orEmpty()) }) continue
                messages += StoredMessage(
                    id = row.number("id")!!,
                    bank = bank,
                    receivedAt = row.number("received_at")!!,
                    reading = reading(row, bank),
                    body = row.text("body"),
                    chosen = row.text("category")?.let(::Category),
                )
            }
        }
        return messages
    }

    /** Null forgets the choice. */
    @Synchronized
    fun choose(messageId: Long, category: Category?) {
        val values = ContentValues().apply { put("category", category?.id) }
        helper.writableDatabase.update("message", values, "id = ?", arrayOf(messageId.toString()))
    }

    /** What to do with everyone the user made a rule for, by [app.budget.parser.Sorter.payeeKey]. */
    @Synchronized
    fun rules(): Map<String, Category> = buildMap {
        helper.writableDatabase.rawQuery("SELECT payee, category FROM rule").use { row ->
            while (row.moveToNext()) put(row.getString(0), Category(row.getString(1)))
        }
    }

    @Synchronized
    fun setRule(payee: String, category: Category?) = replace("rule", "payee", payee) {
        if (category == null) null else ContentValues().apply { put("category", category.id) }
    }

    @Synchronized
    fun budgets(): Budgets {
        val limits = mutableMapOf<String, Long>()
        helper.writableDatabase.rawQuery("SELECT category, monthly_limit FROM budget").use { row ->
            while (row.moveToNext()) limits[row.getString(0)] = row.getLong(1)
        }
        return Budgets(
            total = limits[TOTAL_BUDGET],
            byCategory = limits.minus(TOTAL_BUDGET).mapKeys { Category(it.key) },
        )
    }

    /** A null [category] is the budget for all spending. A null [limit] removes the budget. */
    @Synchronized
    fun setBudget(category: Category?, limit: Long?) = replace("budget", "category", category?.id ?: TOTAL_BUDGET) {
        if (limit == null) null else ContentValues().apply { put("monthly_limit", limit) }
    }

    /** Only what the user added or changed, oldest first. The rest is in [app.budget.parser.Categories]. */
    @Synchronized
    fun categories(): List<CategoryInfo> = buildList {
        helper.writableDatabase.rawQuery("SELECT * FROM category ORDER BY added_at, id").use { row ->
            while (row.moveToNext()) {
                add(
                    CategoryInfo(
                        category = Category(row.text("id")!!),
                        name = row.text("name")!!,
                        color = row.text("color")!!,
                        icon = row.text("icon")!!,
                        parent = row.text("parent")?.let(::Category),
                        isRemoved = row.number("removed") == 1L,
                        movedTo = row.text("moved_to")?.let(::Category),
                    ),
                )
            }
        }
    }

    @Synchronized
    fun saveCategory(info: CategoryInfo) {
        val database = helper.writableDatabase
        val values = ContentValues().apply {
            put("name", info.name)
            put("color", info.color)
            put("icon", info.icon)
            put("parent", info.parent?.id)
            put("removed", if (info.isRemoved) 1 else 0)
            put("moved_to", info.movedTo?.id)
        }
        if (database.update("category", values, "id = ?", arrayOf(info.category.id)) == 0) {
            values.put("id", info.category.id)
            values.put("added_at", System.currentTimeMillis())
            database.insertOrThrow("category", null, values)
        }
    }

    private fun replace(table: String, keyColumn: String, key: String, values: () -> ContentValues?) {
        val database = helper.writableDatabase
        val row = values()
        if (row == null) {
            database.delete(table, "$keyColumn = ?", arrayOf(key))
        } else {
            row.put(keyColumn, key)
            database.insertWithOnConflict(table, null, row, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    /** Every stored row of every table, for a backup. Includes senders that are not chosen now. */
    @Synchronized
    fun export(): JSONObject {
        val tables = JSONObject()
        BACKED_UP.forEach { table ->
            val rows = JSONArray()
            helper.writableDatabase.rawQuery("SELECT * FROM ${table.name}").use { row ->
                while (row.moveToNext()) {
                    val json = JSONObject()
                    table.texts.forEach { json.put(it, row.text(it)) }
                    table.numbers.forEach { json.put(it, row.number(it)) }
                    rows.put(json)
                }
            }
            tables.put(table.name, rows)
        }
        return tables
    }

    /**
     * Adds rows from [export] that are not here yet, all or none. Choices already made on this phone
     * stay. Returns how many messages were added.
     */
    @Synchronized
    fun import(tables: JSONObject): Int {
        val database = helper.writableDatabase
        var added = 0
        database.beginTransaction()
        try {
            BACKED_UP.forEach { table ->
                // Backups made before a table existed do not have it.
                val rows = tables.optJSONArray(table.name) ?: JSONArray()
                for (index in 0 until rows.length()) {
                    val json = rows.getJSONObject(index)
                    val values = ContentValues()
                    table.texts.filter(json::has).forEach { values.put(it, json.getString(it)) }
                    table.numbers.filter(json::has).forEach { values.put(it, json.getLong(it)) }
                    val key = json.getString(table.key)
                    val exists = database.rawQuery("SELECT 1 FROM ${table.name} WHERE ${table.key} = ?", arrayOf(key))
                        .use { it.moveToFirst() }
                    if (!exists) {
                        database.insertOrThrow(table.name, null, values)
                        if (table == MESSAGES) added++
                    } else if (table == MESSAGES && json.has("category")) {
                        val category = ContentValues().apply { put("category", json.getString("category")) }
                        database.update("message", category, "message_key = ? AND category IS NULL", arrayOf(key))
                    }
                }
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        return added
    }

    @Synchronized
    fun close() = helper.close()

    /** Messages deleted from the inbox before the app learned their format. */
    private fun rereadUnderstoodNow(database: SQLiteDatabase) {
        val waiting = mutableListOf<Pair<String, BankMessage>>()
        database.rawQuery(
            "SELECT * FROM message WHERE body IS NOT NULL AND reader_version <> ?", arrayOf<Any>(readerVersion),
        ).use { row ->
            while (row.moveToNext()) {
                val bank = Bank.entries.find { it.name == row.text("bank") } ?: continue
                waiting += row.text("message_key")!! to
                    BankMessage(bank, row.text("sender")!!, row.text("body")!!, row.number("received_at")!!)
            }
        }
        waiting.forEach { (key, message) ->
            val reading = MessageReader.read(message.bank, message.body)
            if (reading == Reading.NotATransaction) {
                database.delete("message", "message_key = ?", arrayOf(key))
            } else {
                database.update("message", values(message, key, reading), "message_key = ?", arrayOf(key))
            }
        }
    }

    private fun values(message: BankMessage, key: String, reading: Reading) = ContentValues().apply {
        val transaction = (reading as? Reading.Recognised)?.transaction
        put("message_key", key)
        put("bank", message.bank.name)
        put("sender", message.sender)
        put("received_at", message.receivedAt)
        put("reader_version", readerVersion)
        put("body", if (transaction == null) message.body else null)
        put("direction", transaction?.direction?.name)
        put("total", transaction?.total)
        put("fees", transaction?.fees)
        put("balance_after", transaction?.balanceAfter)
        put("reference", transaction?.reference)
        put("account", transaction?.account)
        put("counterparty", transaction?.counterparty)
        put("pattern", transaction?.pattern)
    }

    private fun reading(row: Cursor, bank: Bank): Reading {
        val direction = row.text("direction") ?: return Reading.NeedsReview
        return Reading.Recognised(
            Transaction(
                bank = bank,
                direction = Direction.valueOf(direction),
                total = row.number("total")!!,
                fees = row.number("fees")!!,
                balanceAfter = row.number("balance_after"),
                reference = row.text("reference"),
                account = row.text("account"),
                counterparty = row.text("counterparty"),
                pattern = row.text("pattern")!!,
            ),
        )
    }

    /** The same text states the same balance or reference, so it is the same message. */
    private fun key(message: BankMessage): String =
        MessageDigest.getInstance("SHA-256")
            .digest("${message.bank.name}\n${message.body.trim()}".toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun Cursor.text(column: String): String? = getString(getColumnIndexOrThrow(column))
    private fun Cursor.number(column: String): Long? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

    private class Helper(context: Context, name: String, key: ByteArray) :
        SQLiteOpenHelper(context, name, key, null, 3, 0, KeepFile, null, false) {

        override fun onCreate(database: SQLiteDatabase) {
            database.execSQL(
                """
                CREATE TABLE message (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    message_key TEXT NOT NULL UNIQUE,
                    bank TEXT NOT NULL,
                    sender TEXT NOT NULL,
                    received_at INTEGER NOT NULL,
                    reader_version INTEGER NOT NULL,
                    body TEXT,
                    direction TEXT,
                    total INTEGER,
                    fees INTEGER,
                    balance_after INTEGER,
                    reference TEXT,
                    account TEXT,
                    counterparty TEXT,
                    pattern TEXT
                )
                """.trimIndent(),
            )
            onUpgrade(database, 1, 3)
        }

        /** Never drops anything. A new phone runs the same steps after [onCreate]. */
        override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                database.execSQL("ALTER TABLE message ADD COLUMN category TEXT")
                database.execSQL("CREATE TABLE rule (payee TEXT PRIMARY KEY NOT NULL, category TEXT NOT NULL)")
                database.execSQL("CREATE TABLE budget (category TEXT PRIMARY KEY NOT NULL, monthly_limit INTEGER NOT NULL)")
            }
            if (oldVersion < 3) {
                database.execSQL(
                    """
                    CREATE TABLE category (
                        id TEXT PRIMARY KEY NOT NULL,
                        name TEXT NOT NULL,
                        color TEXT NOT NULL,
                        icon TEXT NOT NULL,
                        parent TEXT,
                        removed INTEGER NOT NULL,
                        moved_to TEXT,
                        added_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }
    }

    /** By default the library deletes a file it cannot open. Losing the history is never the right fix. */
    private object KeepFile : DatabaseErrorHandler {
        override fun onCorruption(database: SQLiteDatabase, exception: SQLiteException) {
            throw LockedDataException("The saved data could not be opened", exception)
        }
    }

    companion object {
        private class Table(val name: String, val key: String, val texts: List<String>, val numbers: List<String>)

        /** Every column except the message id, which belongs to one phone. Add new columns here or they are not backed up. */
        private val MESSAGES = Table(
            "message", "message_key",
            listOf(
                "message_key", "bank", "sender", "body", "direction", "reference", "account", "counterparty", "pattern",
                "category",
            ),
            listOf("received_at", "reader_version", "total", "fees", "balance_after"),
        )
        private val BACKED_UP = listOf(
            MESSAGES,
            Table("rule", "payee", listOf("payee", "category"), emptyList()),
            Table("budget", "category", listOf("category"), listOf("monthly_limit")),
            Table("category", "id", listOf("id", "name", "color", "icon", "parent", "moved_to"), listOf("removed", "added_at")),
        )
        private const val TOTAL_BUDGET = "TOTAL"

        @Volatile
        private var shared: MessageDatabase? = null

        /** One instance, because the receiver and the screen may use it at the same time. */
        fun get(context: Context): MessageDatabase =
            shared ?: synchronized(this) { shared ?: MessageDatabase(context).also { shared = it } }
    }
}
