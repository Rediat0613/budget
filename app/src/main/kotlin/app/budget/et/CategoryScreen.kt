@file:OptIn(ExperimentalLayoutApi::class)

package app.budget.et

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.budget.parser.Categories
import app.budget.parser.Category
import app.budget.parser.Direction
import app.budget.parser.Money
import app.budget.parser.MonthSummary
import app.budget.parser.Sorted
import app.budget.parser.SortedBy
import app.budget.parser.Sorter.principal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dayName = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

/** One category or subcategory in one month. */
@Composable
fun CategoryScreen(
    category: Category,
    spending: Spending,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    onOpen: (Category) -> Unit,
    onPick: (Sorted) -> Unit,
    onSetBudget: () -> Unit,
    onEdit: () -> Unit,
    onAddSub: () -> Unit,
    onBack: () -> Unit,
) {
    val categories = spending.categories
    val summary = spending.of(month)
    val limit = spending.budgets.byCategory[category]
    val payments = summary.of(category)
    val color = categories.dyeOf(category).color
    SubPage(categories.of(category).name, onBack) {
        item {
            val amount = summary.total(category)
            categories.parentOf(category)?.let {
                Quiet("Part of ${categories.of(it).name}", Modifier.padding(start = INSET, bottom = 8.dp))
            }
            Group {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryTile(category, Modifier.padding(end = 14.dp), size = 56.dp)
                        Column {
                            Amount(amount, style = MaterialTheme.typography.displaySmall)
                            Quiet("birr in ${month.format(monthName)}")
                        }
                    }
                    if (category.isSpending && category != Category.UNSORTED) {
                        limit?.let { BudgetLine(amount, it, color, Modifier.padding(top = 8.dp)) }
                        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onSetBudget) { Text(if (limit == null) "Set a budget" else "Change budget") }
                            if (!Categories.isFixed(category)) OutlinedButton(onEdit) { Text("Edit category") }
                        }
                    }
                }
            }
        }
        if (!Categories.isFixed(category) && categories.parentOf(category) == null) subcategories(category, spending, summary, onOpen, onAddSub)
        val months = spending.byMonth(category)
        if (months.size > 1 && category != Category.UNSORTED && category != Category.NOT_SPENDING) {
            item(key = "months") {
                SectionTitle("Month by month")
                MonthBars(months, month, if (category.isSpending) color else MaterialTheme.colorScheme.primary, onMonth)
            }
        }
        item {
            SectionTitle(
                "Payments",
                when {
                    payments.isEmpty() -> if (category == Category.UNSORTED) "All sorted." else "Nothing here this month."
                    category == Category.FEES -> "Charges taken with these payments."
                    category == Category.UNSORTED -> "Tap one to say what it was for."
                    else -> "Tap one to change what it was for."
                },
            )
        }
        payments(payments, category, onPick)
    }
}

private fun LazyListScope.subcategories(
    category: Category, spending: Spending, summary: MonthSummary, onOpen: (Category) -> Unit, onAdd: () -> Unit,
) = item(key = "subs") {
    val categories = spending.categories
    val subs = categories.subsOf(category).sortedByDescending { summary.total(it.category) }
    val total = summary.total(category)
    val general = summary.amounts[category] ?: 0
    val color = categories.dyeOf(category).color
    SectionTitle("Subcategories", if (subs.isEmpty()) "Optional. Split this category up if you want more detail." else null)
    subs.forEachIndexed { index, info ->
        val amount = summary.total(info.category)
        val limit = spending.budgets.byCategory[info.category]
        ListRow(
            info.name, { onOpen(info.category) }, place = if (index == 0) Place.FIRST else Place.MIDDLE,
            before = { CategoryTile(info.category) }, after = { Amount(amount) },
            below = {
                if (limit != null) BudgetLine(amount, limit, color)
                else if (amount > 0) ShareBar(amount.toFloat() / total, color, Modifier.padding(top = 8.dp))
            },
        )
    }
    if (subs.isNotEmpty() && general > 0) {
        ListRow(
            "General", null, place = Place.MIDDLE, detail = "Not in a subcategory",
            before = { CategoryTile(category) }, after = { Amount(general) },
            below = { ShareBar(general.toFloat() / total, color, Modifier.padding(top = 8.dp)) },
        )
    }
    ListRow("Add a subcategory", onAdd, place = if (subs.isEmpty()) Place.ONLY else Place.LAST, before = { Tile(Dye.NONE, "add") })
}

/** [items] must be newest first. Without [shownIn], each payment shows its category. */
fun LazyListScope.payments(items: List<Sorted>, shownIn: Category?, onPick: (Sorted) -> Unit) {
    items.groupBy { it.localTime.toLocalDate() }.forEach { (day, payments) ->
        item(key = day.toString()) { DayTitle(day, payments) }
        itemsIndexed(payments, key = { _, item -> item.movement.id }) { index, item ->
            PaymentRow(item, shownIn, Place.of(index, payments.size)) { onPick(item) }
        }
    }
}

internal val Sorted.localTime get() = Instant.ofEpochMilli(movement.time).atZone(ZoneId.systemDefault())

private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM")

private fun dayOf(item: Sorted): String {
    val day = item.localTime.toLocalDate()
    return if (day == LocalDate.now()) "today" else day.format(shortDay)
}

@Composable
private fun DayTitle(day: LocalDate, payments: List<Sorted>) = Row(
    Modifier.fillMaxWidth().padding(start = INSET, end = 14.dp, top = 18.dp, bottom = 8.dp),
) {
    val style = MaterialTheme.typography.labelMedium
    Quiet(if (day == LocalDate.now()) "Today" else day.format(dayName), Modifier.weight(1f), style)
    val spent = payments.filter { it.category.isSpending }.sumOf { it.movement.transaction.principal }
    if (spent > 0 && payments.size > 1) Quiet(plain(spent), style = style)
}

@Composable
internal fun PaymentRow(item: Sorted, shownIn: Category?, place: Place, showsDay: Boolean = false, onClick: () -> Unit) {
    val transaction = item.movement.transaction
    val categories = LocalCategories.current
    val details = listOfNotNull(
        // In a category, only its subcategories are news.
        if (item.category != shownIn && shownIn != Category.FEES) categories.of(item.category).name else null,
        // On the home page the day says more than the bank.
        if (showsDay) dayOf(item) else transaction.bank.displayName,
        item.localTime.format(clock),
        if (shownIn != Category.FEES && transaction.fees > 0) "plus ${plain(transaction.fees)} fees" else null,
        if (item.by == SortedBy.MATCH) "matched automatically" else null,
    )
    ListRow(
        title(item), onClick, place = place, detail = details.joinToString(),
        before = { CategoryTile(item.category) },
        after = {
            Amount(
                if (shownIn == Category.FEES) transaction.fees else transaction.principal,
                sign = if (transaction.direction == Direction.IN) "+" else "",
            )
        },
    )
}

/** An empty amount removes the budget. */
@Composable
fun BudgetDialog(title: String, current: Long?, onSave: (Long?) -> Unit, onCancel: () -> Unit) {
    // The old amount starts selected, so typing replaces it.
    // While amounts are covered, it stays out of sight instead.
    val isCovered = Privacy.isHidden && current != null
    var field by remember { mutableStateOf((current?.takeIf { !isCovered }?.let(::round) ?: "").let { TextFieldValue(it, TextRange(0, it.length)) }) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val text = field.text
    val amount = Money.parseSantim(text)
    val isValid = (text.isBlank() && !isCovered) || (amount != null && amount > 0)
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = it },
                    modifier = Modifier.focusRequester(focus),
                    label = { Text("Birr each month") },
                    singleLine = true,
                    isError = text.isNotBlank() && !isValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(if (isCovered) "Type a new amount. To see or remove the old one, tap Show first." else "Leave it empty for no budget.", Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(amount) }, enabled = isValid) { Text("Save") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
