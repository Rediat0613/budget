package app.budget.et

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.budget.parser.Sorted
import app.budget.parser.Sorter.principal
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val dayAndTime = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm")

/** Every payment of a month by day, or everything that still needs a category. */
@Composable
fun PaymentsScreen(
    spending: Spending,
    month: YearMonth,
    sorting: Boolean,
    onSorting: (Boolean) -> Unit,
    onMonth: (YearMonth) -> Unit,
    onPick: (Sorted, String?) -> Unit,
) = Page {
    item(key = "top") {
        TabTitle("Payments")
        Choices(listOf("All", "To sort (${spending.toSort})"), if (sorting) 1 else 0) { onSorting(it == 1) }
    }
    if (sorting) {
        toSort(spending, onPick)
        return@Page
    }
    val summary = spending.of(month)
    item(key = "month") {
        MonthSwitcher(month, spending.firstMonth, onMonth, Modifier.padding(top = 8.dp))
        Quiet(
            if (summary.sorted.isEmpty()) "Nothing recorded this month." else "Tap a payment to change what it was for.",
            Modifier.padding(start = INSET),
        )
    }
    payments(summary.sorted.sortedByDescending { it.movement.time }, null) { onPick(it, null) }
}

/** From every month. One choice for a name sorts all payments to it. */
private fun LazyListScope.toSort(spending: Spending, onPick: (Sorted, String?) -> Unit) {
    val nameless = spending.unsortedWithoutName
    if (spending.toSort == 0) item { Quiet("All done. Nothing to sort.", Modifier.padding(start = INSET, top = 16.dp)) }
    names("With a name", "Tap one to say what it was for. It counts for every payment to that name.", spending.unsortedPayees, onPick)
    if (nameless.isNotEmpty()) {
        item(key = "nameless") { SectionTitle("No name", "The bank did not say who these went to. Older ones can wait.") }
        itemsIndexed(nameless, key = { _, item -> item.movement.id }) { index, item ->
            ListRow(
                item.movement.transaction.bank.displayName, { onPick(item, null) },
                place = Place.of(index, nameless.size), detail = item.localTime.format(dayAndTime),
                after = { Amount(item.movement.transaction.principal) },
            )
        }
    }
    names(
        "Sent to people", "Optional. These already count under \"Sent to people\". Tap one to be more exact.",
        spending.people, onPick,
    )
}

private fun LazyListScope.names(title: String, detail: String, payees: List<UnsortedPayee>, onPick: (Sorted, String?) -> Unit) {
    if (payees.isEmpty()) return
    item(key = title) { SectionTitle(title, detail) }
    itemsIndexed(payees, key = { _, payee -> payee.latest.movement.id }) { index, payee ->
        ListRow(
            title(payee.latest),
            { onPick(payee.latest, payments(payee.count)) },
            place = Place.of(index, payees.size), detail = payments(payee.count),
            before = { Initial(title(payee.latest)) }, after = { Amount(payee.total) },
        )
    }
}

/** Colour is kept for categories, and these have none yet. */
@Composable
private fun Initial(name: String) = Box(
    Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
    contentAlignment = Alignment.Center,
) {
    Text(
        name.firstOrNull(Char::isLetter)?.uppercase() ?: "#",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall,
    )
}
