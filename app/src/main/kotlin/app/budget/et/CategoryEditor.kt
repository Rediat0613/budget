@file:OptIn(ExperimentalLayoutApi::class)

package app.budget.et

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.budget.parser.Category
import app.budget.parser.CategoryInfo
import java.util.UUID

private const val LONGEST_NAME = 30

/** The contents of a [Sheet]. Without [start] it makes a new category, inside [startParent] if there is one. */
@Composable
fun CategoryEditor(
    start: CategoryInfo?,
    startParent: Category?,
    onSave: (CategoryInfo) -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val categories = LocalCategories.current
    var name by remember { mutableStateOf(start?.name ?: "") }
    var parent by remember { mutableStateOf(if (start == null) startParent else categories.parentOf(start.category)) }
    var color by remember {
        // The colour used least so far.
        val used = categories.main.groupingBy { it.color }.eachCount()
        mutableStateOf(start?.color ?: Dye.entries.filter { it != Dye.NONE && it != Dye.GREY }.minBy { used[it.name] ?: 0 }.name)
    }
    var icon by remember { mutableStateOf(start?.icon ?: startParent?.let { categories.of(it).icon } ?: "star") }
    val isTaken = categories.isNameTaken(name, parent, start?.category)
    val dye = parent?.let(categories::dyeOf) ?: Dye.named(color)

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (start == null) if (parent == null) "New category" else "New subcategory" else "Change category",
            Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
        )
        Button(
            onClick = {
                val category = start?.category ?: Category("own-${UUID.randomUUID()}")
                onSave(CategoryInfo(category, name.trim(), color, icon, parent))
            },
            enabled = name.isNotBlank() && !isTaken,
        ) { Text("Save") }
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Tile(dye, icon, Modifier.padding(end = 14.dp), size = 56.dp)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(LONGEST_NAME) },
            modifier = Modifier.weight(1f),
            label = { Text("Name") },
            singleLine = true,
            isError = isTaken,
            supportingText = if (isTaken) ({ Text("You already have this one.") }) else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
    // There is one level, so a category with subcategories cannot go inside another.
    if (start == null || categories.subsOf(start.category).isEmpty()) {
        ParentPicker(parent, categories.main.filter { it.category != start?.category }) { parent = it }
    }
    if (parent == null) {
        Text("Colour", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Dye.entries.filter { it != Dye.NONE }.forEach { option ->
                Pick(option.label, option == dye, { color = option.name }) {
                    Box(Modifier.size(32.dp).background(option.color, CircleShape))
                }
            }
        }
    }
    Text("Icon", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        CATEGORY_ICONS.forEach { (key, drawable) ->
            Pick(key.replace('_', ' '), key == icon, { icon = key }) { Icon(painterResource(drawable), null) }
        }
    }
    if (onRemove != null) {
        TextButton(onClick = onRemove, Modifier.padding(top = 8.dp)) {
            Icon(painterResource(R.drawable.ic_delete), null, tint = MaterialTheme.colorScheme.error)
            Text("Remove this category", Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ParentPicker(parent: Category?, options: List<CategoryInfo>, onPick: (Category?) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box(Modifier.padding(top = 4.dp)) {
        ListRow(
            if (parent == null) "On its own" else "Inside ${nameOf(parent)}", { isOpen = true },
            detail = if (parent == null) "Tap to make it a subcategory" else "It counts as part of that category", after = { Forward() },
        )
        DropdownMenu(isOpen, { isOpen = false }, Modifier.heightIn(max = 420.dp)) {
            DropdownMenuItem({ Text("On its own") }, { onPick(null); isOpen = false })
            options.forEach { info ->
                DropdownMenuItem(
                    { Text(info.name) }, { onPick(info.category); isOpen = false },
                    leadingIcon = { CategoryTile(info.category, size = 28.dp) },
                )
            }
        }
    }
}

@Composable
private fun Pick(label: String, isPicked: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) = Box(
    Modifier.size(48.dp).clip(MaterialTheme.shapes.medium)
        .then(if (isPicked) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium) else Modifier)
        .selectable(isPicked, role = Role.RadioButton, onClick = onClick)
        .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { content() }

/** Says what happens to the payments. [onRemove] gets the category as it should be saved. */
@Composable
fun RemoveDialog(info: CategoryInfo, spending: Spending, onRemove: (CategoryInfo) -> Unit, onCancel: () -> Unit) {
    val categories = spending.categories
    val count = remember { spending.count(info.category) }
    val parent = categories.parentOf(info.category)
    val subs = categories.subsOf(info.category)
    var movedTo by remember { mutableStateOf<Category?>(null) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Remove ${info.name}?") },
        text = {
            Column {
                Text(
                    listOfNotNull(
                        if (subs.isEmpty()) null else "${subs.joinToString { it.name }} will go too.",
                        when {
                            parent != null -> if (count == 0) null else "Its ${payments(count)} will count under ${categories.of(parent).name}."
                            count == 0 -> "It has no payments."
                            else -> "Where should its ${payments(count)} go?"
                        },
                        if (parent != null || count == 0) "You can bring it back later." else null,
                    ).joinToString(" "),
                )
                if (parent == null && count > 0) {
                    val options = categories.main.filter { it.category != info.category }
                    LazyColumn(Modifier.padding(top = 8.dp).heightIn(max = 320.dp)) {
                        item { Destination("Not sorted", movedTo == null) { movedTo = null } }
                        items(options, key = { it.category.id }) { Destination(it.name, movedTo == it.category) { movedTo = it.category } }
                    }
                    Text("You can bring it back later.", Modifier.padding(top = 12.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onRemove(info.copy(isRemoved = true, movedTo = movedTo)) }) {
                Text("Remove", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun Destination(name: String, isPicked: Boolean, onPick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(isPicked, role = Role.RadioButton, onClick = onPick).padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(isPicked, null)
    Text(name, Modifier.padding(start = 12.dp))
}
