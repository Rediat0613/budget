package app.budget.et

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.budget.parser.Bank
import app.budget.parser.Categories
import app.budget.parser.Category
import app.budget.parser.CategoryInfo
import app.budget.parser.Senders
import app.budget.parser.Sorted
import java.io.Serializable
import java.time.YearMonth

private enum class Tab(val label: String, val icon: Int) {
    HOME("Home", R.drawable.ic_home),
    PAYMENTS("Payments", R.drawable.ic_payments),
    CATEGORIES("Categories", R.drawable.ic_categories),
    SETTINGS("Settings", R.drawable.ic_settings),
}

private enum class Kind { CATEGORY, BANK, REPORT }

/** A page opened on top of a tab. */
private data class Opened(val kind: Kind, val id: String = "") : Serializable

/** What the category editor was opened for. Neither means a new category. */
private class Editing(val info: CategoryInfo? = null, val parent: Category? = null)

private class Picking(val item: Sorted, val wholeName: String?)

@Composable
fun BudgetScreen(
    state: UiState,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    onTheme: (ThemeChoice) -> Unit,
    onHidesOnOpen: (Boolean) -> Unit,
    onLocks: (Boolean) -> Unit,
    onCloseGuide: () -> Unit,
    onRestored: () -> Unit,
    onSort: (Sorted, Category?, Boolean) -> Unit,
    onSaveCategory: (CategoryInfo) -> Unit,
    onSetBudget: (Category?, Long?) -> Unit,
    onChoose: (Bank, Set<String>) -> Unit,
) = BudgetTheme {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    var pages by rememberSaveable { mutableStateOf(emptyList<Opened>()) }
    /** The id of a category, or empty for the whole month. */
    var budgetOf by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf<Bank?>(null) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    var editing by remember { mutableStateOf<Editing?>(null) }
    var removing by remember { mutableStateOf<CategoryInfo?>(null) }
    val (startBackup, startRestore) = rememberBackupActions(onRestored)
    val spending = state.spending
    // Keeps each page's place in its list.
    val places = rememberSaveableStateHolder()

    fun open(kind: Kind, id: String = "") { pages = pages + Opened(kind, id) }
    fun back() { pages = pages.dropLast(1) }

    SystemBars()
    CompositionLocalProvider(LocalCategories provides (spending?.categories ?: Categories())) {
        Scaffold(
            bottomBar = {
                if (state.hasPermission) {
                    Tabs(state, tab) {
                        // Tapping a tab always leads to its first page.
                        pages = emptyList()
                        tab = it
                    }
                }
            },
        ) { insets ->
            Column(Modifier.fillMaxSize().padding(bottom = insets.calculateBottomPadding())) {
                Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }
                if (!state.hasPermission) {
                    Page { item { PermissionRequest(state.wasRefused, onAllow, onOpenSettings) } }
                    return@Column
                }
                val page = pages.lastOrNull()
                places.SaveableStateProvider(page?.toString() ?: tab.name) {
                    when {
                        page?.kind == Kind.BANK -> {
                            val bank = Bank.valueOf(page.id)
                            BankScreen(
                                bank = bank,
                                history = state.history?.get(bank),
                                similarSenders = Senders.similar(bank, state.senders, state.inbox.orEmpty().map { it.name }),
                                onChangeSender = { choosing = bank },
                                onBack = ::back,
                            )
                        }
                        spending != null && page != null -> when (page.kind) {
                            Kind.CATEGORY -> CategoryScreen(
                                Category(page.id), spending, month,
                                onMonth = { month = it },
                                onOpen = { open(Kind.CATEGORY, it.id) },
                                onPick = { picking = Picking(it, null) },
                                onSetBudget = { budgetOf = page.id },
                                onEdit = { editing = Editing(spending.categories.of(Category(page.id))) },
                                onAddSub = { editing = Editing(parent = Category(page.id)) },
                                onBack = ::back,
                            )
                            else -> {
                                val report = remember(state) {
                                    state.history?.report(BuildConfig.VERSION_NAME, state.senders, state.inbox.orEmpty()).orEmpty() +
                                        spending.report()
                                }
                                ReportScreen(report, state.detections, ::back)
                            }
                        }
                        tab == Tab.SETTINGS -> SettingsScreen(
                            state,
                            onTheme = onTheme,
                            onHidesOnOpen = onHidesOnOpen,
                            onLocks = onLocks,
                            onOpenBank = { if (state.senders[it].isNullOrEmpty()) choosing = it else open(Kind.BANK, it.name) },
                            onReport = { open(Kind.REPORT) },
                            onBackup = startBackup,
                            onRestore = startRestore,
                        )
                        spending?.firstMonth == null -> Page {
                            item {
                                when {
                                    state.savedDataProblem -> SavedDataProblem()
                                    spending == null -> Quiet("Reading your messages…", Modifier.padding(vertical = 24.dp))
                                    else -> Welcome(state, { tab = Tab.SETTINGS }, startRestore)
                                }
                            }
                        }
                        tab == Tab.HOME -> Page {
                            if (state.savedDataProblem) item { SavedDataProblem() }
                            home(
                                state, spending, month,
                                HomeActions(
                                    onMonth = { month = it },
                                    onOpen = { open(Kind.CATEGORY, it.id) },
                                    onPick = { picking = Picking(it, null) },
                                    onSetBudget = { budgetOf = "" },
                                    onAllPayments = { sorting = false; tab = Tab.PAYMENTS },
                                    onAllCategories = { tab = Tab.CATEGORIES },
                                    onSort = { sorting = true; tab = Tab.PAYMENTS },
                                    onBackup = startBackup,
                                    onCloseGuide = onCloseGuide,
                                ),
                            )
                        }
                        tab == Tab.PAYMENTS -> PaymentsScreen(
                            spending, month, sorting,
                            onSorting = { sorting = it },
                            onMonth = { month = it },
                            onPick = { item, wholeName -> picking = Picking(item, wholeName) },
                        )
                        else -> CategoriesScreen(
                            spending, month,
                            onMonth = { month = it },
                            onOpen = { open(Kind.CATEGORY, it.id) },
                            onSetBudget = { budgetOf = "" },
                            onEdit = { editing = Editing(it) },
                            onSave = onSaveCategory,
                        )
                    }
                }
            }
        }

        picking?.let { picked ->
            val item = picked.item
            CategorySheet(
                item, picked.wholeName,
                onSave = { category, everyPayment -> onSort(item, category, everyPayment); picking = null },
                onSaveCategory = onSaveCategory,
                onCancel = { picking = null },
            )
        }
        editing?.let { target ->
            Sheet({ editing = null }) {
                CategoryEditor(
                    target.info, target.parent,
                    onSave = { onSaveCategory(it); editing = null },
                    onRemove = target.info?.takeIf { spending?.categories?.isShown(it.category) == true }?.let {
                        { editing = null; removing = it }
                    },
                )
            }
        }
    }

    val budget = budgetOf
    if (budget != null && spending != null) {
        val target = budget.takeIf { it.isNotEmpty() }?.let(::Category)
        BudgetDialog(
            title = target?.let { spending.categories.of(it).name } ?: "Budget for the month",
            current = if (target == null) spending.budgets.total else spending.budgets.byCategory[target],
            onSave = { onSetBudget(target, it); budgetOf = null },
            onCancel = { budgetOf = null },
        )
    }
    val leaving = removing
    if (leaving != null && spending != null) {
        RemoveDialog(
            leaving, spending,
            onRemove = {
                onSaveCategory(it)
                removing = null
                // Its page, and those of its subcategories, have nothing to show any more.
                val gone = spending.categories.withSubs(it.category).map(Category::id)
                pages = pages.filterNot { page -> page.kind == Kind.CATEGORY && page.id in gone }
            },
            onCancel = { removing = null },
        )
    }
    choosing?.let { bank ->
        SenderPicker(
            bank = bank,
            chosen = state.senders[bank].orEmpty(),
            inbox = state.inbox.orEmpty().sortedByDescending { sender ->
                bank.keywords.any { sender.name.contains(it, ignoreCase = true) }
            },
            onSave = { onChoose(bank, it); choosing = null },
            onCancel = { choosing = null },
        )
    }
}

@Composable
private fun Tabs(state: UiState, current: Tab, onTab: (Tab) -> Unit) = NavigationBar {
    val spending = state.spending
    Tab.entries.forEach { item ->
        NavigationBarItem(
            selected = item == current,
            onClick = { onTab(item) },
            icon = {
                val hasWork = item == Tab.PAYMENTS && spending != null && spending.toSort > 0
                BadgedBox(badge = { if (hasWork) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                    Icon(painterResource(item.icon), null)
                }
            },
            label = {
                // Four names share the width, so very large text would break them.
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.25f))) {
                    Text(item.label, maxLines = 1, softWrap = false)
                }
            },
        )
    }
}

/** Keeps the clock and battery readable, also when the theme changes while the app is open. */
@Composable
internal fun SystemBars() {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val isDark = isSystemInDarkTheme()
    LaunchedEffect(isDark) {
        val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
        activity.enableEdgeToEdge(bars, bars)
        activity.window.setBackgroundDrawableResource(R.color.ground)
    }
}

@Composable
private fun SavedDataProblem() = Surface(
    Modifier.padding(bottom = 16.dp),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.errorContainer,
) {
    Text(
        "Your saved history could not be opened. Nothing has been deleted. Do not uninstall the app; ask for help first.",
        Modifier.padding(16.dp),
    )
}

/** Before anything was read: a new phone, or no bank set up yet. */
@Composable
private fun Welcome(state: UiState, onSetUp: () -> Unit, onRestore: () -> Unit) =
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageTitle("No transactions yet")
        Text(
            if (state.senders.values.all { it.isEmpty() }) "Choose which senders are your banks, and Budget will read their messages."
            else "Budget will fill in as your banks send messages.",
        )
        Button(onClick = onSetUp) { Text("Choose banks") }
        Text("Moving from another phone?", Modifier.padding(top = 12.dp))
        OutlinedButton(onClick = onRestore) { Text("Restore a backup") }
    }

@Composable
private fun PermissionRequest(wasRefused: Boolean, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PageTitle("See where your money goes")
        Column {
            Point(R.drawable.ic_payments, "Reads your bank messages", "Only from the banks you choose. You type nothing in.", Place.FIRST)
            Point(R.drawable.ic_wallet, "Stays on this phone", "The app has no internet access, and what it saves is encrypted.", Place.MIDDLE)
            Point(R.drawable.ic_eye_off, "Hides your amounts", "They stay covered until you tap Show. A fingerprint or PIN opens the app.", Place.LAST)
        }
        Button(onClick = onAllow, Modifier.fillMaxWidth()) { Text("Allow SMS access") }
        if (wasRefused) {
            Text("SMS access is off. In app settings, open the three-dot menu and tap \"Allow restricted settings\" if it is there. Then go to Permissions, SMS, Allow.")
            OutlinedButton(onClick = onOpenSettings) { Text("Open app settings") }
        }
    }
}

@Composable
private fun Point(icon: Int, title: String, detail: String, place: Place) = ListRow(
    title, null, place = place, detail = detail,
    before = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary) },
)
