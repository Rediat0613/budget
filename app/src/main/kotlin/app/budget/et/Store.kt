package app.budget.et

import android.content.Context
import android.content.SharedPreferences
import app.budget.parser.Bank
import org.json.JSONArray
import org.json.JSONObject

enum class AppState { OPEN, CLOSED, CLOSED_SINCE_RESTART }

data class Detection(val bank: Bank, val sender: String, val receivedAt: Long, val appState: AppState)

/** Holds settings, sender names and times only. Everything read from messages goes in [MessageDatabase]. */
class Store(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("budget", Context.MODE_PRIVATE)

    /** A bank with an empty set was cleared by the user. A bank with no entry was never set. */
    var senders: Map<Bank, Set<String>>
        get() {
            val json = JSONObject(prefs.getString(SENDERS, null) ?: return emptyMap())
            return Bank.entries.filter { json.has(it.name) }.associateWith { bank ->
                val names = json.getJSONArray(bank.name)
                (0 until names.length()).map(names::getString).toSet()
            }
        }
        set(value) {
            val json = JSONObject()
            value.forEach { (bank, names) -> json.put(bank.name, JSONArray(names)) }
            prefs.edit().putString(SENDERS, json.toString()).commit()
        }

    /** The phone's restart counter the last time the app was opened. */
    var bootCountAtLastOpen: Int
        get() = prefs.getInt(BOOT_COUNT, -1)
        set(value) {
            prefs.edit().putInt(BOOT_COUNT, value).commit()
        }

    var theme: ThemeChoice
        get() = ThemeChoice.entries.find { it.name == prefs.getString(THEME, null) } ?: ThemeChoice.SYSTEM
        set(value) {
            prefs.edit().putString(THEME, value.name).commit()
        }

    /** Whether amounts are covered every time the app is opened. */
    var hidesOnOpen: Boolean
        get() = prefs.getBoolean(HIDES, true)
        set(value) {
            prefs.edit().putBoolean(HIDES, value).commit()
        }

    /** Whether the app asks for a fingerprint or PIN. */
    var locks: Boolean
        get() = prefs.getBoolean(LOCKS, true)
        set(value) {
            prefs.edit().putBoolean(LOCKS, value).commit()
        }

    /** The first steps on the home page, until they are done or closed. */
    var showsGuide: Boolean
        get() = prefs.getBoolean(GUIDE, true)
        set(value) {
            prefs.edit().putBoolean(GUIDE, value).commit()
        }

    var lastBackupAt: Long?
        get() = prefs.getLong(LAST_BACKUP, 0).takeIf { it > 0 }
        set(value) {
            prefs.edit().putLong(LAST_BACKUP, value ?: 0).commit()
        }

    val detections: List<Detection>
        get() {
            val array = JSONArray(prefs.getString(DETECTIONS, "[]"))
            return (0 until array.length()).map(array::getJSONObject).mapNotNull { item ->
                Detection(
                    bank = Bank.entries.find { it.name == item.getString("bank") } ?: return@mapNotNull null,
                    sender = item.getString("sender"),
                    receivedAt = item.getLong("receivedAt"),
                    appState = AppState.valueOf(item.getString("appState")),
                )
            }
        }

    @Synchronized
    fun addDetection(detection: Detection) {
        val array = JSONArray()
        (listOf(detection) + detections).take(MAX_DETECTIONS).forEach {
            array.put(
                JSONObject()
                    .put("bank", it.bank.name)
                    .put("sender", it.sender)
                    .put("receivedAt", it.receivedAt)
                    .put("appState", it.appState.name),
            )
        }
        // commit, not apply: Android may stop the process as soon as the receiver returns.
        prefs.edit().putString(DETECTIONS, array.toString()).commit()
    }

    fun onChange(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    private companion object {
        const val SENDERS = "senders"
        const val DETECTIONS = "detections"
        const val THEME = "theme"
        const val HIDES = "hidesOnOpen"
        const val LOCKS = "locks"
        const val GUIDE = "showsGuide"
        const val LAST_BACKUP = "lastBackupAt"
        const val BOOT_COUNT = "bootCount"
        const val MAX_DETECTIONS = 100
    }
}
