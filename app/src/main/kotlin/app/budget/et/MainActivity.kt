package app.budget.et

import android.Manifest
import android.app.UiModeManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import app.budget.parser.Bank
import app.budget.parser.Categories
import app.budget.parser.Category
import app.budget.parser.Senders
import app.budget.parser.Sorted
import app.budget.parser.Sorter
import java.util.concurrent.Executors

data class UiState(
    val hasPermission: Boolean = false,
    val wasRefused: Boolean = false,
    val inbox: List<InboxSender>? = null,
    val senders: Map<Bank, Set<String>> = emptyMap(),
    val detections: List<Detection> = emptyList(),
    val history: Map<Bank, BankHistory>? = null,
    val spending: Spending? = null,
    val savedDataProblem: Boolean = false,
    val lastBackupAt: Long? = null,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val hidesOnOpen: Boolean = true,
    val locks: Boolean = true,
    val canLock: Boolean = false,
    val showsGuide: Boolean = false,
)

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private var state by mutableStateOf(UiState())
    private var lockProblem by mutableStateOf<String?>(null)

    /** One at a time, so an older read can never replace a newer one. */
    private val reader = Executors.newSingleThreadExecutor()

    /** Codes and adverts from the last inbox read. Used only on [reader]. */
    private var others: List<BankMessage> = emptyList()

    private val storeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread {
            state = state.copy(
                senders = store.senders, detections = store.detections, lastBackupAt = store.lastBackupAt,
            )
        }
    }

    private val inboxObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (!isDestroyed) refresh()
        }
    }

    private val askPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            refresh()
            if (!state.hasPermission) state = state.copy(wasRefused = true)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Turning the phone also creates this again, and must not change what is covered.
        val isOpening = savedInstanceState == null || !openedInThisProcess
        openedInThisProcess = true
        store = Store(this)
        // Someone new first reads what the app does, and there is nothing to protect yet.
        if (store.bootCountAtLastOpen == NEVER_OPENED) Lock.app.open()
        store.bootCountAtLastOpen = bootCount()
        state = state.copy(theme = store.theme, hidesOnOpen = store.hidesOnOpen, locks = store.locks, showsGuide = store.showsGuide)
        if (isOpening) Privacy.isHidden = store.hidesOnOpen
        coverInRecents()
        setContent {
            // Keeps the open page for after unlocking.
            val screens = rememberSaveableStateHolder()
            if (Lock.app.isLocked) {
                LockScreen(lockProblem, ::unlock)
                return@setContent
            }
            screens.SaveableStateProvider("app") {
                BudgetScreen(
                    state = state,
                    onAllow = { askPermission.launch(SMS_PERMISSIONS) },
                    onOpenSettings = {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
                        )
                    },
                    onTheme = ::setTheme,
                    onHidesOnOpen = {
                        store.hidesOnOpen = it
                        coverInRecents()
                        state = state.copy(hidesOnOpen = it)
                    },
                    onLocks = ::setLocks,
                    onCloseGuide = {
                        store.showsGuide = false
                        state = state.copy(showsGuide = false)
                    },
                    onRestored = ::refresh,
                    onSort = ::sort,
                    onSaveCategory = { info -> change { it.saveCategory(info) } },
                    onSetBudget = { category, limit -> change { it.setBudget(category, limit) } },
                    onChoose = { bank, names ->
                        // One sender belongs to one bank, so take it away from any other.
                        val others = store.senders.filterKeys { it != bank }
                            .mapValues { (_, existing) ->
                                existing.filterNot { a -> names.any { Senders.matches(a, it) } }.toSet()
                            }
                        store.senders = others + (bank to names)
                        refresh()
                    },
                )
            }
        }
    }

    /** The list of open apps would show the last screen. */
    private fun coverInRecents() = setRecentsScreenshotEnabled(!store.hidesOnOpen && !store.locks)

    private fun unlock() {
        hasAsked = true
        lockProblem = null
        confirmOwner("Unlock Budget", onProblem = { lockProblem = it }) { Lock.app.open() }
    }

    /** Turning the lock off asks first, or anyone who finds the app open could do it. */
    private fun setLocks(locks: Boolean) {
        fun save() {
            store.locks = locks
            coverInRecents()
            state = state.copy(locks = locks)
        }
        if (locks) save() else confirmOwner("Turn off the lock", onConfirmed = ::save)
    }

    override fun onStart() {
        super.onStart()
        val canLock = canLock(this)
        state = state.copy(canLock = canLock)
        Lock.app.onReturn(isOn = store.locks && canLock, now = SystemClock.elapsedRealtime())
        store.onChange(storeListener)
        contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, inboxObserver)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (Lock.app.isLocked && !hasAsked) unlock()
    }

    override fun onPause() {
        if (!isChangingConfigurations) Lock.app.onLeave(SystemClock.elapsedRealtime())
        // Android can call onStop seconds later, when the app may already be open again. Turning the phone does not count.
        if (store.hidesOnOpen && !isChangingConfigurations) Privacy.isHidden = true
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations) hasAsked = false
        contentResolver.unregisterContentObserver(inboxObserver)
        store.removeListener(storeListener)
        super.onStop()
    }

    override fun onDestroy() {
        reader.shutdown()
        super.onDestroy()
    }

    /** Android remembers this too, so the app also starts in the right colours. */
    private fun setTheme(theme: ThemeChoice) {
        store.theme = theme
        state = state.copy(theme = theme)
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (theme) {
                ThemeChoice.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeChoice.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeChoice.DARK -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }

    private fun refresh() {
        val granted = SMS_PERMISSIONS.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        state = state.copy(
            hasPermission = granted, senders = store.senders, detections = store.detections, lastBackupAt = store.lastBackupAt,
        )
        if (!granted) return
        reader.execute {
            val inbox = Inbox.businessSenders(applicationContext)
            runOnUiThread {
                // The screen may have closed or rotated while the inbox was being read.
                if (isDestroyed) return@runOnUiThread
                val current = store.senders
                val updated = Senders.withSuggestions(current, inbox.map { it.name })
                if (updated != current) store.senders = updated
                state = state.copy(inbox = inbox, senders = updated)
                readHistory(updated)
            }
        }
    }

    private fun readHistory(senders: Map<Bank, Set<String>>) {
        reader.execute {
            try {
                val database = MessageDatabase.get(applicationContext)
                if (state.history == null) {
                    // Show what is already saved while the inbox is read.
                    show(database, senders)
                }
                others = database.save(Inbox.bankMessages(applicationContext, senders))
                show(database, senders)
            } catch (e: Exception) {
                Log.e("Budget", "Saved data problem: ${e.javaClass.simpleName}")
                runOnUiThread { state = state.copy(savedDataProblem = true) }
            }
        }
    }

    private fun show(database: MessageDatabase, senders: Map<Bank, Set<String>>) {
        val saved = database.load(senders)
        val history = BankHistory.build(saved, others)
        val chosen = buildMap { saved.forEach { message -> message.chosen?.let { put(message.id, it) } } }
        val spending = Spending.build(
            history, chosen, database.rules(), database.budgets(), Categories(database.categories()),
        )
        runOnUiThread { state = state.copy(history = history, spending = spending, savedDataProblem = false) }
    }

    /** Saves something the user decided, then shows its effect without reading the inbox again. */
    private fun change(edit: (MessageDatabase) -> Unit) {
        val senders = store.senders
        reader.execute {
            try {
                val database = MessageDatabase.get(applicationContext)
                edit(database)
                show(database, senders)
            } catch (e: Exception) {
                Log.e("Budget", "Saved data problem: ${e.javaClass.simpleName}")
                runOnUiThread { state = state.copy(savedDataProblem = true) }
            }
        }
    }

    /** [everyPayment] makes it a rule for that person or shop. A null [category] forgets the choice. */
    private fun sort(item: Sorted, category: Category?, everyPayment: Boolean) = change { database ->
        val payee = Sorter.payeeKey(item.movement.transaction.counterparty)
        if (everyPayment && payee != null) {
            database.setRule(payee, category)
            database.choose(item.movement.id, null)
        } else {
            database.choose(item.movement.id, category)
        }
    }

    companion object {
        private const val NEVER_OPENED = -1

        /** Asks by itself once each time the app is opened, also when the phone is turned. After that the user taps the button. */
        private var hasAsked = false

        private val SMS_PERMISSIONS = arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)

        /** False when Android started the app only to deliver an SMS. */
        @Volatile
        var openedInThisProcess = false
            private set
    }
}
