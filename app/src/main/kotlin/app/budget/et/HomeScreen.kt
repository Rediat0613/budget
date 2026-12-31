package app.budget.et

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.budget.parser.Category
import app.budget.parser.MonthSummary
import app.budget.parser.Sorted
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private const val CATEGORIES_SHOWN = 5
private const val PAYMENTS_SHOWN = 3

/** What the home page can lead to. */
class HomeActions(
    val onMonth: (YearMonth) -> Unit,
    val onOpen: (Category) -> Unit,
    val onPick: (Sorted) -> Unit,
    val onSetBudget: () -> Unit,
    val onAllPayments: () -> Unit,
    val onAllCategories: () -> Unit,
    val onSort: () -> Unit,
    val onBackup: () -> Unit,
    val onCloseGuide: () -> Unit,
)

/** The month in one look: how much, what is left, and on what. */
fun LazyListScope.home(state: UiState, spending: Spending, month: YearMonth, actions: HomeActions) {
    val summary = spending.of(month)
    val limit = spending.budgets.total
    item(key = "top") {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            MonthSwitcher(month, spending.firstMonth, actions.onMonth, Modifier.weight(1f))
            HideButton()
        }
        Total(summary, limit, actions.onSetBudget)
        Row(Modifier.padding(top = 8.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Money received", "+", summary.received, Modifier.weight(1f).fillMaxHeight()) { actions.onOpen(Category.INCOME) }
            Stat("Between my accounts", "", summary.amounts[Category.NOT_SPENDING] ?: 0, Modifier.weight(1f).fillMaxHeight()) {
                actions.onOpen(Category.NOT_SPENDING)
            }
        }
    }
    val steps = listOf(
        Step("Sort a payment", "Say what it was for", spending.hasChoices, actions.onSort),
        Step("Set a budget", "See what is left each day", spending.budgets != Budgets(), actions.onSetBudget),
        Step("Make a backup", "In case you lose this phone", state.lastBackupAt != null, actions.onBackup),
    )
    if (state.showsGuide && steps.any { !it.isDone }) {
        item(key = "guide") { Guide(steps, actions.onCloseGuide) }
    } else {
        if (spending.toSort > 0) {
            item(key = "sort") {
                Notice("${spending.toSort} to sort", "Say what these payments were for", "Sort", actions.onSort)
            }
        }
        if (backupIsOverdue(state.lastBackupAt)) {
            item(key = "backup") {
                Notice(
                    if (state.lastBackupAt == null) "No backup yet" else "Last backup ${ago(state.lastBackupAt)}",
                    "In case you lose this phone", "Back up", actions.onBackup,
                )
            }
        }
    }

    val categories = spendingCategories(spending, summary).filter { summary.total(it) > 0 }
    val shown = categories.take(CATEGORIES_SHOWN)
    item(key = "categories") { SectionLink("Where it went", "See all", actions.onAllCategories) }
    if (shown.isEmpty()) item { Quiet("Nothing spent this month.", Modifier.padding(start = INSET, bottom = 8.dp)) }
    itemsIndexed(shown, key = { _, category -> category.id }) { index, category ->
        val amount = summary.total(category)
        val budget = spending.budgets.byCategory[category]
        val share = amount.toFloat() / summary.spent
        ListRow(
            nameOf(category), { actions.onOpen(category) }, place = Place.of(index, shown.size),
            detail = if (budget != null) leftOf(amount, budget) else percent(share),
            detailColor = if (budget != null && amount > budget) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
            before = { CategoryTile(category) },
            after = { WholeAmount(amount) },
            below = { ShareBar(share, spending.categories.dyeOf(category).color, Modifier.padding(top = 6.dp)) },
        )
    }

    val latest = summary.sorted.sortedByDescending { it.movement.time }.take(PAYMENTS_SHOWN)
    if (latest.isNotEmpty()) {
        item(key = "latest") { SectionLink("Latest payments", "See all", actions.onAllPayments) }
        itemsIndexed(latest, key = { _, item -> item.movement.id }) { index, item ->
            PaymentRow(item, null, Place.of(index, latest.size), showsDay = true) { actions.onPick(item) }
        }
    }
    val months = spending.byMonth(null)
    if (months.size > 1) {
        item(key = "months") {
            SectionTitle("Month by month", "Tap a month to open it.")
            MonthBars(months, month, MaterialTheme.colorScheme.primary, actions.onMonth)
        }
    }
}

private fun percent(share: Float): String = if (share < .01f) "Under 1% of spending" else "${Math.round(share * 100)}% of spending"

/** Most spent first. */
internal fun spendingCategories(spending: Spending, summary: MonthSummary): List<Category> =
    (spending.categories.main.map { it.category } + Category.FEES + Category.UNSORTED).sortedByDescending(summary::total)

/** Turns red when the month is over its budget. */
@Composable
private fun Total(summary: MonthSummary, limit: Long?, onSetBudget: () -> Unit) {
    val isOver = limit != null && summary.spent > limit
    val type = MaterialTheme.typography
    val quiet = Color.White.copy(alpha = .82f)
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLarge, if (isOver) TotalCardOver else TotalCard, Color.White) {
        Column(Modifier.padding(20.dp)) {
            Text(
                if (summary.month == YearMonth.now()) "Spent this month" else "Spent in ${summary.month.format(monthOnly)}",
                style = type.titleMedium, color = quiet,
            )
            Row(Modifier.semantics(mergeDescendants = true) {}) {
                val amount = whole(summary.spent)
                Text(
                    amount, Modifier.alignByBaseline(), maxLines = 1,
                    style = (if (amount.length > 8) type.displayMedium else type.displayLarge).copy(fontFeatureSettings = "tnum"),
                )
                Text("birr", Modifier.alignByBaseline().padding(start = 8.dp), style = type.titleLarge)
            }
            if (limit == null) {
                Button(
                    onSetBudget, Modifier.padding(top = 12.dp), colors = ButtonDefaults.buttonColors(Color.White, TotalCard),
                ) { Text("Set a monthly budget") }
                return@Column
            }
            Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(10.dp).background(Color.White.copy(alpha = .25f), CircleShape)) {
                Box(
                    Modifier.fillMaxWidth((summary.spent.toFloat() / limit).coerceIn(.02f, 1f)).fillMaxHeight()
                        .background(Color.White, CircleShape),
                )
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(top = 10.dp)) {
                    Text(leftOf(summary.spent, limit), style = type.titleMedium)
                    if (!isOver) perDay(summary.month, limit - summary.spent)?.let { Text(it, color = quiet, style = type.bodyMedium) }
                }
                TextButton(onSetBudget, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text("Change") }
            }
        }
    }
}

private val monthOnly = DateTimeFormatter.ofPattern("MMMM")

/** Only for the current month. */
private fun perDay(month: YearMonth, left: Long): String? {
    val today = LocalDate.now()
    if (month != YearMonth.from(today)) return null
    val days = month.lengthOfMonth() - today.dayOfMonth + 1
    return if (days == 1) "Last day of the month" else "About ${whole(left / days)} a day for $days days"
}

@Composable
private fun Stat(label: String, sign: String, amount: Long, modifier: Modifier, onClick: () -> Unit) =
    Group(modifier, onClick = onClick) {
        Column(Modifier.padding(14.dp)) {
            Quiet(label, style = MaterialTheme.typography.bodySmall)
            Text((if (amount > 0 && !Privacy.isHidden) sign else "") + whole(amount), style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
    }

@Composable
internal fun WholeAmount(santim: Long) =
    Text(whole(santim), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), maxLines = 1)

/** Something that waits for the user, with one button. */
@Composable
private fun Notice(title: String, detail: String, action: String, onClick: () -> Unit) = Surface(
    Modifier.fillMaxWidth().padding(top = 8.dp), MaterialTheme.shapes.large, MaterialTheme.colorScheme.primaryContainer,
) {
    Row(Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick) { Text(action) }
    }
}

private class Step(val title: String, val detail: String, val isDone: Boolean, val onStart: () -> Unit)

/** The first things to do, for someone new. */
@Composable
private fun Guide(steps: List<Step>, onClose: () -> Unit) = Column {
    Row(Modifier.padding(start = INSET, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Getting started", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        TextButton(onClose) { Text("Close") }
    }
    steps.forEachIndexed { index, step ->
        val color = if (step.isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        ListRow(
            step.title, step.onStart.takeIf { !step.isDone }, place = Place.of(index, steps.size),
            detail = if (step.isDone) "Done" else step.detail,
            before = { Icon(painterResource(if (step.isDone) R.drawable.ic_done else R.drawable.ic_todo), null, tint = color) },
            after = if (step.isDone) null else ({ Forward() }),
        )
    }
}
