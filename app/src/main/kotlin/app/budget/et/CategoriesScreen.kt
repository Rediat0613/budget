package app.budget.et

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.budget.parser.Category
import app.budget.parser.CategoryInfo
import java.time.YearMonth

/** Every category with what was spent and its budget, and the place to add one or bring one back. */
@Composable
fun CategoriesScreen(
    spending: Spending,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    onOpen: (Category) -> Unit,
    onSetBudget: () -> Unit,
    onEdit: (CategoryInfo?) -> Unit,
    onSave: (CategoryInfo) -> Unit,
) {
    val categories = spending.categories
    val summary = spending.of(month)
    val limits = spending.budgets.byCategory
    val total = spending.budgets.total
    val planned = categories.main.sumOf { limits[it.category] ?: 0 } + (limits[Category.FEES] ?: 0)
    val rows = spendingCategories(spending, summary).filter { it != Category.UNSORTED || summary.total(it) > 0 }
    val removed = categories.removed.filter { info -> categories.parentOf(info.category)?.let(categories::isShown) != false }
    Page {
        item(key = "top") {
            TabTitle("Categories")
            ListRow("Add a category", { onEdit(null) }, before = { Tile(Dye.NONE, "add") })
            MonthSwitcher(month, spending.firstMonth, onMonth, Modifier.padding(top = 8.dp))
            Quiet(
                "Tap a category to see its payments, set a budget, split it up or remove it.",
                Modifier.padding(start = INSET, end = INSET, bottom = 12.dp),
            )
            ListRow(
                "Whole month", onSetBudget, Modifier.padding(bottom = 10.dp),
                detail = if (total == null) "No budget. Tap to set one" else null,
                after = { WholeAmount(summary.spent) },
                below = total?.let { { BudgetLine(summary.spent, it, MaterialTheme.colorScheme.primary) } },
            )
            if (total != null && planned > total) {
                Quiet(
                    "Your category budgets add up to ${whole(planned)}, more than the ${whole(total)} for the month.",
                    Modifier.padding(start = INSET, end = INSET, bottom = 12.dp),
                )
            }
        }
        itemsIndexed(rows, key = { _, category -> category.id }) { index, category ->
            val amount = summary.total(category)
            val limit = limits[category]
            val subs = categories.subsOf(category)
            ListRow(
                nameOf(category), { onOpen(category) }, place = Place.of(index, rows.size),
                detail = when {
                    category == Category.UNSORTED -> "Tap to say what these were for"
                    subs.isNotEmpty() -> subs.take(3).joinToString { it.name } + if (subs.size > 3) " and ${subs.size - 3} more" else ""
                    else -> null
                },
                before = { CategoryTile(category) },
                after = { WholeAmount(amount) },
                below = limit?.let { { BudgetLine(amount, it, categories.dyeOf(category).color) } },
            )
        }
        if (removed.isNotEmpty()) {
            item(key = "removed") { SectionTitle("Removed", "Bringing one back also brings back its payments.") }
            itemsIndexed(removed, key = { _, info -> info.category.id }) { index, info ->
                ListRow(
                    info.name, null, place = Place.of(index, removed.size),
                    before = { CategoryTile(info.category) },
                    after = {
                        TextButton(
                            onClick = {
                                val back = info.copy(isRemoved = false, movedTo = null)
                                // Someone may have added another one with this name since.
                                if (categories.isNameTaken(info.name, categories.parentOf(info.category), info.category)) onEdit(back)
                                else onSave(back)
                            },
                        ) { Text("Bring back") }
                    },
                )
            }
        }
    }
}
