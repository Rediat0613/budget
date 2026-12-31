package app.budget.et

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import app.budget.parser.Categories
import app.budget.parser.Category
import java.time.YearMonth
import java.time.format.DateTimeFormatter

internal val MARGIN = 16.dp

/** Lines up text on the page with text inside a [ListRow]. */
internal val INSET = 4.dp

@Composable
fun Page(list: LazyListState = rememberLazyListState(), top: Dp = 12.dp, content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize(),
    state = list,
    contentPadding = PaddingValues(start = MARGIN, end = MARGIN, top = top, bottom = 32.dp),
    content = content,
)

/** A page opened from another one. */
@Composable
fun SubPage(
    title: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    Page {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton(onBack, Modifier.offset(x = (-12).dp)) {
                    Icon(painterResource(R.drawable.ic_back), null)
                    Text("Back", Modifier.padding(start = 4.dp))
                }
                HideButton()
            }
            PageTitle(title, Modifier.padding(bottom = 8.dp))
        }
        content()
    }
}

@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(horizontal = INSET).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)

@Composable
fun SectionTitle(title: String, detail: String? = null) {
    Column(Modifier.padding(start = INSET, end = INSET, top = 28.dp, bottom = 10.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (detail != null) Quiet(detail)
    }
}

/** Supporting text. */
@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium) =
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = style)

@Composable
fun IconAction(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = IconButton(onClick, modifier, enabled) { Icon(painterResource(icon), label) }

/** The top of a tab. */
@Composable
fun TabTitle(title: String) = Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
    PageTitle(title, Modifier.weight(1f))
    HideButton()
}

/** Covers or shows every amount in the app. */
@Composable
fun HideButton() = FilledTonalButton(
    onClick = { Privacy.isHidden = !Privacy.isHidden },
    modifier = Modifier.semantics { contentDescription = if (Privacy.isHidden) "Show amounts" else "Hide amounts" },
    contentPadding = PaddingValues(horizontal = 14.dp),
) {
    Icon(painterResource(if (Privacy.isHidden) R.drawable.ic_eye else R.drawable.ic_eye_off), null, Modifier.size(20.dp))
    Text(if (Privacy.isHidden) "Show" else "Hide", Modifier.padding(start = 8.dp))
}

@Composable
fun MonthSwitcher(month: YearMonth, first: YearMonth?, onMonth: (YearMonth) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically,
) {
    IconAction(R.drawable.ic_back, "Earlier month", { onMonth(month.minusMonths(1)) }, enabled = first != null && month > first)
    Text(month.format(monthName), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge)
    IconAction(R.drawable.ic_forward, "Later month", { onMonth(month.plusMonths(1)) }, enabled = month < YearMonth.now())
}

internal val monthName: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")

/** Switches between a few views or settings. */
@Composable
fun Choices(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape).padding(4.dp).height(IntrinsicSize.Min).selectableGroup(),
) {
    labels.forEachIndexed { index, label ->
        val isSelected = index == selected
        Box(
            Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .selectable(isSelected, role = Role.RadioButton) { onSelect(index) }
                .heightIn(min = 40.dp).padding(horizontal = 6.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** A heading with a way to see the rest. */
@Composable
fun SectionLink(title: String, action: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = INSET, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    TextButton(onClick) {
        Text(action)
        Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(18.dp))
    }
}

/** Rows of one group sit close together, and only its outer corners are round. */
enum class Place(top: Dp, bottom: Dp) {
    ONLY(18.dp, 18.dp), FIRST(18.dp, 4.dp), MIDDLE(4.dp, 4.dp), LAST(4.dp, 18.dp);

    val shape = RoundedCornerShape(top, top, bottom, bottom)

    companion object {
        fun of(index: Int, count: Int) = when {
            count == 1 -> ONLY
            index == 0 -> FIRST
            index == count - 1 -> LAST
            else -> MIDDLE
        }
    }
}

/** A tappable line with something before it, a title and details, and something after it. */
@Composable
fun ListRow(
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    place: Place = Place.ONLY,
    detail: String? = null,
    detailColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    before: (@Composable () -> Unit)? = null,
    after: (@Composable () -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
) = Group(modifier, place, onClick) {
    Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (before != null) Box(Modifier.padding(end = 14.dp)) { before() }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (detail != null) Text(detail, color = detailColor, style = MaterialTheme.typography.bodySmall)
                }
                after?.invoke()
            }
            below?.invoke()
        }
    }
}

/** The surface behind one row of a group. */
@Composable
fun Group(modifier: Modifier = Modifier, place: Place = Place.ONLY, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val whole = modifier.fillMaxWidth().padding(bottom = 2.dp)
    val color = MaterialTheme.colorScheme.surfaceContainerLowest
    if (onClick == null) Surface(whole, place.shape, color, content = content)
    else Surface(onClick, whole, shape = place.shape, color = color, content = content)
}

/** The colour and icon of a category. */
@Composable
fun CategoryTile(category: Category, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val categories = LocalCategories.current
    Tile(categories.dyeOf(category), categories.of(category).icon, modifier, size)
}

@Composable
fun Tile(dye: Dye, icon: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val scheme = MaterialTheme.colorScheme
    val isPlain = dye == Dye.NONE
    Box(
        modifier.size(size).background(if (isPlain) scheme.surfaceContainerHighest else dye.color, RoundedCornerShape(size * .3f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(iconOf(icon)), null, Modifier.size(size * .58f), tint = if (isPlain) scheme.onSurfaceVariant else TileInk)
    }
}

private val TileInk = Color(0xFF101412)

val LocalCategories = staticCompositionLocalOf { Categories() }

@Composable
fun nameOf(category: Category): String = LocalCategories.current.of(category).name

@Composable
fun Forward() = Icon(painterResource(R.drawable.ic_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)

/** The cents are quieter, so the birr can be read at a glance down a list. */
@Composable
fun Amount(
    santim: Long,
    modifier: Modifier = Modifier,
    sign: String = "",
    style: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val color = LocalContentColor.current
    val text = plain(santim)
    val cents = if (Privacy.isHidden) 0 else 3
    Text(
        buildAnnotatedString {
            append(sign + text.dropLast(cents))
            withStyle(SpanStyle(color = color.copy(alpha = .66f))) { append(text.takeLast(cents)) }
        },
        modifier,
        // Digits of equal width, so amounts line up.
        style = style.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
    )
}

/** How much of a budget is used. */
@Composable
fun BudgetLine(spent: Long, limit: Long, color: Color, modifier: Modifier = Modifier) {
    val isOver = spent > limit
    Column(modifier.padding(top = 8.dp)) {
        ShareBar(spent.toFloat() / limit, if (isOver) MaterialTheme.colorScheme.error else color)
        Text(
            leftOf(spent, limit),
            Modifier.padding(top = 4.dp),
            color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
fun ShareBar(share: Float, color: Color, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) {
        Box(Modifier.fillMaxWidth(share.coerceIn(.02f, 1f)).fillMaxHeight().background(color, CircleShape))
    }

/** What was spent in each month. A tap opens that month. */
@Composable
fun MonthBars(months: List<Pair<YearMonth, Long>>, selected: YearMonth, color: Color, onMonth: (YearMonth) -> Unit) = Group {
    val most = months.maxOf { it.second }.coerceAtLeast(1)
    val list = rememberLazyListState()
    LaunchedEffect(selected) {
        val index = months.size - 1 - months.indexOfFirst { it.first == selected }
        if (list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.scrollToItem(index)
    }
    // Reversed, so it opens at this month and older ones are to the left.
    LazyRow(Modifier.fillMaxWidth(), list, contentPadding = PaddingValues(8.dp), reverseLayout = true) {
        items(months.asReversed(), key = { it.first.toString() }) { (month, amount) ->
            val isSelected = month == selected
            Column(
                Modifier.clip(MaterialTheme.shapes.medium)
                    .selectable(isSelected, role = Role.Tab) { onMonth(month) }
                    .clearAndSetSemantics {
                        contentDescription = "${month.format(monthName)}, ${plain(amount)} birr"
                        this.selected = isSelected
                    }
                    .width(56.dp).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                val text = if (isSelected) MaterialTheme.colorScheme.onSurface else quiet
                Box(Modifier.height(110.dp), contentAlignment = Alignment.BottomCenter) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(compact(amount), color = text, style = MaterialTheme.typography.labelSmall)
                        Box(
                            Modifier.padding(top = 4.dp).width(30.dp).height((84.dp * (amount.toFloat() / most)).coerceAtLeast(2.dp))
                                .background(
                                    if (isSelected) color else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                ),
                        )
                    }
                }
                Text(
                    month.format(if (month.monthValue == 1) shortWithYear else shortMonth), Modifier.padding(top = 6.dp),
                    color = text, style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

private val shortMonth = DateTimeFormatter.ofPattern("MMM")
private val shortWithYear = DateTimeFormatter.ofPattern("MMM yy")

internal fun payments(count: Int) = "$count ${if (count == 1) "payment" else "payments"}"
