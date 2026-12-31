package app.budget.et

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.budget.parser.Bank
import app.budget.parser.Direction
import app.budget.parser.Money
import app.budget.parser.Redactor

private const val SHOWN = 100

@Composable
fun BankScreen(
    bank: Bank,
    history: BankHistory?,
    similarSenders: List<String>,
    onChangeSender: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    SubPage(bank.displayName, onBack) {
        item { if (history == null) Quiet("No messages from this bank.", Modifier.padding(vertical = 16.dp)) else Summary(history) }
        if (similarSenders.isNotEmpty()) {
            item {
                Text(
                    "This bank may also use: ${similarSenders.joinToString()}. Tap Change sender to add it.",
                    Modifier.padding(bottom = 12.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        item { OutlinedButton(onClick = onChangeSender) { Text("Change sender") } }

        if (history != null && history.needsReview.isNotEmpty()) {
            item {
                SectionTitle("Not understood")
                Text(
                    "Copy hides numbers, reference codes and links, but names stay. Check before you share.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(history.needsReview.take(SHOWN), key = { "review ${it.id}" }) { message ->
                val body = message.body.orEmpty()
                Column(Modifier.padding(vertical = 10.dp)) {
                    Text(date(message.receivedAt), style = MaterialTheme.typography.labelMedium)
                    Text(body)
                    TextButton(
                        onClick = { context.copy(Redactor.hideNumbers(body)) },
                        contentPadding = PaddingValues(0.dp),
                    ) { Text("Copy with numbers hidden") }
                }
                HorizontalDivider()
            }
        }

        if (history != null && history.transactions.isNotEmpty()) {
            item { SectionTitle("Transactions") }
            val shown = history.transactions.take(SHOWN)
            itemsIndexed(shown, key = { _, item -> item.id }) { index, item -> TransactionRow(item, Place.of(index, shown.size)) }
            if (history.transactions.size > SHOWN) {
                item { Text("Showing the latest $SHOWN.", Modifier.padding(vertical = 12.dp)) }
            }
        }
    }
}

@Composable
private fun Summary(history: BankHistory) {
    Column(Modifier.padding(vertical = 16.dp)) {
        Text("${history.transactions.size} transactions read")
        Text("${history.needsReview.size} not understood")
        if (history.ledger.repeats > 0) Text("${history.ledger.repeats} repeat messages left out")
        Text("${history.other.size} other messages, such as codes and adverts")
        if (history.ledger.checked > 0) {
            Text("Balance adds up for ${history.ledger.matched + history.ledger.adjusted} of ${history.ledger.checked}")
            if (history.ledger.adjusted > 0) {
                Text("${history.ledger.adjusted} of those include a small charge the message did not mention")
            }
        }
    }
}

@Composable
private fun TransactionRow(dated: DatedTransaction, place: Place) {
    val transaction = dated.transaction
    val isIn = transaction.direction == Direction.IN
    val details = listOfNotNull(
        date(dated.receivedAt),
        if (transaction.fees > 0) "includes ${plain(transaction.fees)} fees" else null,
        if (dated.unstatedFees > 0) "${plain(dated.unstatedFees)} of it not in the message" else null,
        transaction.balanceAfter?.let { "balance ${plain(it)}" },
    )
    ListRow(
        transaction.counterparty ?: if (isIn) "Money in" else "Money out", null, place = place,
        detail = details.joinToString(),
        after = { Amount(transaction.total, sign = if (isIn) "+" else "-") },
    )
}

@Composable
internal fun date(time: Long): String =
    DateUtils.formatDateTime(
        LocalContext.current, time,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )

internal fun Context.copy(text: String) {
    val clip = ClipData.newPlainText("Bank message", text)
    clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
