package app.budget.et

import app.budget.parser.Bank
import app.budget.parser.Senders
import org.json.JSONArray
import org.json.JSONObject

/** What a backup holds: every saved table, and which sender belongs to which bank. */
class BackupContent(val createdAt: Long, val senders: Map<Bank, Set<String>>, val tables: JSONObject) {
    fun toBytes(): ByteArray = JSONObject()
        .put("createdAt", createdAt)
        .put("senders", JSONObject().apply { senders.forEach { (bank, names) -> put(bank.name, JSONArray(names)) } })
        .put("tables", tables)
        .toString().toByteArray()

    companion object {
        fun fromBytes(bytes: ByteArray): BackupContent {
            val json = JSONObject(String(bytes))
            val senders = json.getJSONObject("senders")
            return BackupContent(
                createdAt = json.getLong("createdAt"),
                senders = Bank.entries.filter { senders.has(it.name) }.associateWith { bank ->
                    val names = senders.getJSONArray(bank.name)
                    (0 until names.length()).map(names::getString).toSet()
                },
                // Version 0.9 saved only messages, under this name.
                tables = json.optJSONObject("tables") ?: JSONObject().put("message", json.getJSONArray("messages")),
            )
        }

        /** Keeps every choice made on this phone, and adds the backup's where they do not clash. */
        fun mergeSenders(current: Map<Bank, Set<String>>, backup: Map<Bank, Set<String>>): Map<Bank, Set<String>> {
            val merged = current.toMutableMap()
            backup.forEach { (bank, names) ->
                val new = names.filter { name -> merged.values.flatten().none { Senders.matches(it, name) } }
                if (new.isNotEmpty() || bank !in merged) merged[bank] = merged[bank].orEmpty() + new
            }
            return merged
        }
    }
}
