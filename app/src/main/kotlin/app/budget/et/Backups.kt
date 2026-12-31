package app.budget.et

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

sealed interface BackupState {
    data object Idle : BackupState
    data class Working(val text: String) : BackupState
    /** Encrypted and waiting for the user to say where it goes. */
    data object ReadyToSave : BackupState
    data object ChoosingPlace : BackupState
    class NeedsPassword(val file: ByteArray, val wasWrong: Boolean) : BackupState
    data class Finished(val message: String, val restored: Boolean = false) : BackupState
    data class Failed(val message: String) : BackupState
}

/**
 * Makes and restores backups. Shared by the whole app, not tied to the screen, so turning the phone
 * does not interrupt it.
 */
object Backups {
    var state by mutableStateOf<BackupState>(BackupState.Idle)
        private set

    private val worker = Executors.newSingleThreadExecutor()

    /**
     * Encrypts first and asks where to save afterwards. The password is then never kept while
     * another app is on screen, and cancelling leaves no empty file behind.
     */
    fun prepare(context: Context, password: String) = work(context, "Encrypting…") { app ->
        val content = BackupContent(System.currentTimeMillis(), Store(app).senders, MessageDatabase.get(app).export())
        pending(app).writeBytes(BackupFile.lock(content.toBytes(), password))
        BackupState.ReadyToSave
    }

    fun choosingPlace() {
        state = BackupState.ChoosingPlace
    }

    fun save(context: Context, place: Uri?) {
        if (place == null) {
            pending(context).delete()
            state = BackupState.Idle
            return
        }
        work(context, "Saving…") { app ->
            val file = pending(app)
            if (!file.exists()) throw BackupException("The backup was interrupted. Please start again.")
            val bytes = file.readBytes()
            val output = app.contentResolver.openOutputStream(place, "wt") ?: throw IOException("No output")
            output.use { it.write(bytes) }
            // Only a copy that reads back the same counts as a backup.
            val saved = app.contentResolver.openInputStream(place)?.use { it.readBytes() }
            if (!bytes.contentEquals(saved)) throw IOException("Different when read back")
            Store(app).lastBackupAt = System.currentTimeMillis()
            file.delete()
            BackupState.Finished("Backup saved and checked.")
        }
    }

    fun open(context: Context, place: Uri?) {
        if (place == null) return
        work(context, "Opening…") { app ->
            val file = app.contentResolver.openInputStream(place)?.use { it.readBytes() } ?: throw IOException("No input")
            BackupFile.check(file)
            BackupState.NeedsPassword(file, wasWrong = false)
        }
    }

    fun restore(context: Context, file: ByteArray, password: String) = work(context, "Restoring…") { app ->
        try {
            val content = BackupContent.fromBytes(BackupFile.unlock(file, password))
            val added = MessageDatabase.get(app).import(content.tables)
            val store = Store(app)
            store.senders = BackupContent.mergeSenders(store.senders, content.senders)
            store.lastBackupAt = maxOf(store.lastBackupAt ?: 0, content.createdAt)
            val existing = content.tables.getJSONArray("message").length() - added
            BackupState.Finished("Restored $added saved messages. $existing were already here.", restored = true)
        } catch (_: WrongPasswordException) {
            BackupState.NeedsPassword(file, wasWrong = true)
        }
    }

    fun dismiss() {
        state = BackupState.Idle
    }

    private fun work(context: Context, text: String, task: (Context) -> BackupState) {
        state = BackupState.Working(text)
        val app = context.applicationContext
        worker.execute {
            state = try {
                task(app)
            } catch (e: BackupException) {
                BackupState.Failed(e.message.orEmpty())
            } catch (e: Exception) {
                Log.e("Budget", "Backup problem: ${e.javaClass.simpleName}")
                BackupState.Failed("That did not work. Nothing on this phone was changed. If you were saving a backup, do not rely on that file.")
            }
        }
    }

    private fun pending(context: Context) = File(context.cacheDir, "pending.budgetbackup")
}
