package app.budget.et

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.budget.parser.Bank
import app.budget.parser.Senders

@Composable
fun SettingsScreen(
    state: UiState,
    onTheme: (ThemeChoice) -> Unit,
    onOpenBank: (Bank) -> Unit,
    onReport: () -> Unit,
    onHidesOnOpen: (Boolean) -> Unit,
    onLocks: (Boolean) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) = Page {
    item {
        TabTitle("Settings")
        SectionTitle("Privacy")
        SwitchRow(
            "Hide amounts when I open the app", "Tap Show at the top of any page to see them.",
            Place.FIRST, state.hidesOnOpen, onChange = onHidesOnOpen,
        )
        SwitchRow(
            "Lock the app",
            if (state.canLock) "Opens with your fingerprint or the phone's PIN. Locks again after a minute away."
            else "Set a screen lock on the phone first.",
            Place.LAST, state.locks && state.canLock, state.canLock, onLocks,
        )
        SectionTitle("Theme")
        Choices(ThemeChoice.entries.map { it.label }, state.theme.ordinal) { onTheme(ThemeChoice.entries[it]) }
        BackupSection(state.lastBackupAt, state.history != null && !state.savedDataProblem, onBackup, onRestore)
        SectionTitle("Banks", "Tap one to see what was read from its messages.")
    }
    itemsIndexed(Bank.entries, key = { _, bank -> bank.name }) { index, bank ->
        BankRow(Place.of(index, Bank.entries.size), bank, state.senders[bank].orEmpty(), state.inbox, state.history?.get(bank)) { onOpenBank(bank) }
    }
    item {
        SectionTitle("Help")
        ListRow(
            "Report for fixing problems", onReport.takeIf { state.history != null },
            detail = "Counts and message wording, with names and amounts hidden", after = { Forward() },
        )
    }
}

@Composable
private fun SwitchRow(
    title: String, detail: String, place: Place, isOn: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit,
) = Group(place = place) {
    Row(
        Modifier.fillMaxWidth().toggleable(isOn, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Quiet(detail, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = isOn, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun BankRow(
    place: Place,
    bank: Bank,
    senders: Set<String>,
    inbox: List<InboxSender>?,
    history: BankHistory?,
    onClick: () -> Unit,
) {
    val last = inbox?.filter { found -> senders.any { Senders.matches(it, found.name) } }?.maxOfOrNull { it.lastReceivedAt }
    val unread = history?.needsReview?.size ?: 0
    ListRow(
        bank.displayName, onClick, place = place,
        detail = when {
            senders.isEmpty() -> "Not set up. Tap to choose its sender"
            history == null -> "No messages yet"
            else -> listOfNotNull(
                "${history.transactions.size} transactions",
                if (unread > 0) "$unread not understood" else null,
                last?.let { "last message ${ago(it)}" },
            ).joinToString()
        },
        after = { Forward() },
    )
}

@Composable
fun SenderPicker(
    bank: Bank,
    chosen: Set<String>,
    inbox: List<InboxSender>,
    onSave: (Set<String>) -> Unit,
    onCancel: () -> Unit,
) {
    var selected by remember(bank) {
        // Use the spelling in the list, so a sender saved under another spelling still shows as ticked.
        mutableStateOf(chosen.map { name -> inbox.find { Senders.matches(it.name, name) }?.name ?: name }.toSet())
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(bank.displayName) },
        text = {
            if (inbox.isEmpty()) {
                Text("No business senders found in your inbox.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(inbox, key = { it.name }) { sender ->
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(sender.name in selected, role = Role.Checkbox) { on ->
                                    selected = if (on) selected + sender.name else selected - sender.name
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = sender.name in selected, onCheckedChange = null)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(sender.name)
                                Text(
                                    "${sender.count} ${if (sender.count == 1) "message" else "messages"}, last ${ago(sender.lastReceivedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(selected) }, enabled = inbox.isNotEmpty()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

internal fun ago(time: Long): String {
    val now = System.currentTimeMillis()
    if (now - time < DateUtils.MINUTE_IN_MILLIS) return "just now"
    return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
}
