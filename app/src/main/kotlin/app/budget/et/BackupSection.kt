package app.budget.et

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private const val SHORTEST_PASSWORD = 12
private const val OVERDUE_AFTER = 14 * 24 * 60 * 60 * 1000L

fun backupIsOverdue(lastBackupAt: Long?): Boolean =
    lastBackupAt == null || System.currentTimeMillis() - lastBackupAt > OVERDUE_AFTER

@Composable
fun BackupSection(lastBackupAt: Long?, canBackUp: Boolean, onStart: () -> Unit, onRestore: () -> Unit) {
    Column {
        SectionTitle(
            "Backup",
            when {
                lastBackupAt == null -> "None yet. If you lose this phone, this history is lost with it."
                backupIsOverdue(lastBackupAt) -> "Last backup ${ago(lastBackupAt)}. Time for a new one."
                else -> "Last backup ${ago(lastBackupAt)}."
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onStart, enabled = canBackUp) { Text("Back up") }
            OutlinedButton(onClick = onRestore, enabled = canBackUp) { Text("Restore") }
        }
    }
}

/** The dialogs and file pickers. Returns what the two buttons should do. */
@Composable
fun rememberBackupActions(onRestored: () -> Unit): Pair<() -> Unit, () -> Unit> {
    val context = LocalContext.current
    var choosingPassword by rememberSaveable { mutableStateOf(false) }
    val savePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { Backups.save(context, it) }
    val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { Backups.open(context, it) }

    val state = Backups.state
    LaunchedEffect(state) {
        if (state == BackupState.ReadyToSave) {
            Backups.choosingPlace()
            savePicker.launch("budget-${LocalDate.now()}.budgetbackup")
        }
        if (state is BackupState.Finished && state.restored) onRestored()
    }

    if (choosingPassword) {
        NewPasswordDialog(
            onDone = { choosingPassword = false; Backups.prepare(context, it) },
            onCancel = { choosingPassword = false },
        )
    }
    when (state) {
        is BackupState.Working -> AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Text(state.text) })
        is BackupState.NeedsPassword -> OldPasswordDialog(
            wasWrong = state.wasWrong,
            onDone = { Backups.restore(context, state.file, it) },
            onCancel = Backups::dismiss,
        )
        is BackupState.Finished -> Message("Done", state.message)
        is BackupState.Failed -> Message("Problem", state.message)
        else -> Unit
    }
    return Pair({ choosingPassword = true }, { openPicker.launch(arrayOf("*/*")) })
}

@Composable
private fun Message(title: String, text: String) = AlertDialog(
    onDismissRequest = Backups::dismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onClick = Backups::dismiss) { Text("OK") } },
)

// Typed passwords use remember, not rememberSaveable, so Android never writes them to storage.
@Composable
private fun NewPasswordDialog(onDone: (String) -> Unit, onCancel: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val longEnough = password.trim().length >= SHORTEST_PASSWORD
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Choose a backup password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("At least $SHORTEST_PASSWORD characters. Four unrelated words work well. Without it nobody can open the backup, so write it down somewhere other than this phone.")
                PasswordField("Password", password, visible) { password = it }
                PasswordField("Same password again", again, visible) { again = it }
                ShowPassword(visible) { visible = it }
                if (again.isNotEmpty() && again != password) {
                    Text("The two do not match yet.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(password) }, enabled = longEnough && again == password) { Text("Continue") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun OldPasswordDialog(wasWrong: Boolean, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Backup password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Restoring only adds what is missing. Nothing on this phone is removed.")
                PasswordField("Password", password, visible) { password = it }
                ShowPassword(visible) { visible = it }
                if (wasWrong) Text(WrongPasswordException().message.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = { onDone(password) }, enabled = password.isNotBlank()) { Text("Restore") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun PasswordField(label: String, value: String, visible: Boolean, onChange: (String) -> Unit) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    label = { Text(label) },
    singleLine = true,
    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun ShowPassword(visible: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(visible, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(checked = visible, onCheckedChange = null)
    Text("Show password", Modifier.padding(start = 12.dp))
}
