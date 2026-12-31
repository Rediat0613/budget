@file:OptIn(ExperimentalMaterial3Api::class)

package app.budget.et

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.budget.parser.Category
import app.budget.parser.CategoryInfo
import app.budget.parser.Direction
import app.budget.parser.Sorted
import app.budget.parser.SortedBy
import app.budget.parser.Sorter
import app.budget.parser.Sorter.principal

@Composable
fun Sheet(onCancel: () -> Unit, content: @Composable ColumnScope.() -> Unit) = ModalBottomSheet(
    onDismissRequest = onCancel,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.background,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = MARGIN, end = MARGIN, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Asks what a payment was for. One tap saves it, or two when the category has subcategories. */
@Composable
fun CategorySheet(
    item: Sorted,
    /** Describes all payments to this name, when the choice is for all of them. */
    wholeName: String?,
    /** A null category forgets the choice. True means every payment to this name. */
    onSave: (Category?, Boolean) -> Unit,
    onSaveCategory: (CategoryInfo) -> Unit,
    onCancel: () -> Unit,
) {
    val categories = LocalCategories.current
    val transaction = item.movement.transaction
    val payee = transaction.counterparty.takeIf { Sorter.payeeKey(it) != null }
    var everyPayment by remember { mutableStateOf(wholeName != null || (payee != null && item.by != SortedBy.YOU)) }
    var opened by remember { mutableStateOf<CategoryInfo?>(null) }
    var isAdding by remember { mutableStateOf(false) }
    val inside = opened
    Sheet(onCancel) {
        if (isAdding) {
            CategoryEditor(null, inside?.category, onSave = { onSaveCategory(it); onSave(it.category, everyPayment) })
            return@Sheet
        }
        if (inside != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconAction(R.drawable.ic_back, "All categories", { opened = null }, Modifier.offset(x = (-12).dp))
                Text(inside.name, style = MaterialTheme.typography.headlineSmall)
            }
            val subs = categories.subsOf(inside.category)
            ListRow(
                "General", { onSave(inside.category, everyPayment) }, place = Place.FIRST, detail = "No subcategory",
                before = { CategoryTile(inside.category) },
            )
            subs.forEach { sub ->
                ListRow(sub.name, { onSave(sub.category, everyPayment) }, place = Place.MIDDLE, before = { CategoryTile(sub.category) })
            }
            ListRow("New subcategory", { isAdding = true }, place = Place.LAST, before = { Tile(Dye.NONE, "add") })
            return@Sheet
        }

        Text("What was this for?", style = MaterialTheme.typography.headlineSmall)
        Quiet("${title(item)}, ${wholeName ?: "${plain(transaction.principal)} birr"}")
        if (payee != null && wholeName == null) EveryPayment(title(item), transaction.direction, everyPayment) { everyPayment = it }
        val current = item.category.takeIf { it != Category.UNSORTED }
        if (transaction.direction == Direction.IN) {
            ListRow(
                nameOf(Category.INCOME), { onSave(Category.INCOME, everyPayment) }, place = Place.FIRST,
                before = { CategoryTile(Category.INCOME) },
            )
        } else {
            // Long names need more room when the phone's text is set large.
            val columns = LocalDensity.current.fontScale.let { if (it > 1.3f) 2 else if (it > 1.1f) 3 else 4 }
            (categories.main + null).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { info ->
                        if (info == null) {
                            Choice("New category", null, false, { Tile(Dye.NONE, "add", size = 48.dp) }, Modifier.weight(1f)) { isAdding = true }
                        } else {
                            val subs = categories.subsOf(info.category).size
                            Choice(
                                info.name, if (subs > 0) "$subs inside" else null,
                                current in categories.withSubs(info.category),
                                { CategoryTile(info.category, size = 48.dp) }, Modifier.weight(1f),
                            ) { if (subs > 0) opened = info else onSave(info.category, everyPayment) }
                        }
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        ListRow(
            nameOf(Category.NOT_SPENDING), { onSave(Category.NOT_SPENDING, everyPayment) },
            place = if (transaction.direction == Direction.IN) Place.LAST else Place.ONLY,
            detail = "Does not count as spending", before = { CategoryTile(Category.NOT_SPENDING) },
        )
        if (item.by == SortedBy.YOU || item.by == SortedBy.RULE) {
            TextButton(onClick = { onSave(null, item.by == SortedBy.RULE) }) { Text("Undo my choice") }
        }
    }
}

@Composable
private fun EveryPayment(payee: String, direction: Direction, isOn: Boolean, onChange: (Boolean) -> Unit) = Group {
    Row(
        Modifier.fillMaxWidth().toggleable(isOn, role = Role.Switch, onValueChange = onChange).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (direction == Direction.IN) "Do this for everything from $payee" else "Do this for every payment to $payee",
            Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(checked = isOn, onCheckedChange = null)
    }
}

@Composable
private fun Choice(
    name: String, detail: String?, isCurrent: Boolean, tile: @Composable () -> Unit, modifier: Modifier, onClick: () -> Unit,
) = Surface(
    onClick, modifier.semantics { selected = isCurrent },
    shape = MaterialTheme.shapes.large,
    color = if (isCurrent) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
    border = if (isCurrent) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
) {
    Column(Modifier.padding(horizontal = 2.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        tile()
        Text(
            name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center, minLines = if (detail == null) 2 else 1, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) Quiet(detail, style = MaterialTheme.typography.labelSmall)
    }
}

/** Telebirr puts a shop's number before its name. */
private val SHOP_NUMBER = Regex("""^\d+ - (?=.)""")

internal fun title(item: Sorted): String {
    val transaction = item.movement.transaction
    return transaction.counterparty?.replace(SHOP_NUMBER, "") ?: if (transaction.direction == Direction.IN) "Money in" else "Payment"
}
