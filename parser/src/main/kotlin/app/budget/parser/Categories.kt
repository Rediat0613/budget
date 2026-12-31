package app.budget.parser

/** How a category looks and where it belongs. [color] and [icon] are names the app knows how to draw. */
data class CategoryInfo(
    val category: Category,
    val name: String,
    val color: String,
    val icon: String,
    /** The category this is a subcategory of. There is only one level of them. */
    val parent: Category? = null,
    val isRemoved: Boolean = false,
    /** Where the payments of a removed category count now. Null means they need sorting again. */
    val movedTo: Category? = null,
)

/**
 * The categories the app comes with, plus what the user added or changed.
 *
 * Removing a category only marks it. Its payments keep pointing at it and are led on by [resolve],
 * so bringing it back undoes everything.
 */
class Categories(changes: List<CategoryInfo> = emptyList()) {
    private val all: Map<Category, CategoryInfo> = buildMap {
        BUILT_IN.forEach { put(it.category, it) }
        changes.forEach { if (it.category !in FIXED) put(it.category, it) }
    }

    /** Everything a payment can be given to by hand, without subcategories. */
    val main: List<CategoryInfo> = all.values.filter { it.category !in FIXED && !it.isRemoved && parentOf(it.category) == null }

    val removed: List<CategoryInfo> = all.values.filter { it.isRemoved }

    fun of(category: Category): CategoryInfo = all[category] ?: all.getValue(Category.UNSORTED)

    /** Two phones' backups can together make a subcategory of a subcategory. That one then stands alone. */
    fun parentOf(category: Category): Category? =
        all[category]?.parent?.let(all::get)?.takeIf { it.parent == null && it.category !in FIXED }?.category

    fun subsOf(category: Category): List<CategoryInfo> =
        all.values.filter { !it.isRemoved && parentOf(it.category) == category }

    fun withSubs(category: Category): Set<Category> = subsOf(category).mapTo(mutableSetOf(category)) { it.category }

    /** The category that counts, now that some may be removed. Null means none does. */
    fun resolve(category: Category): Category? {
        var current: Category? = category
        val seen = mutableSetOf<Category>()
        while (current != null && seen.add(current)) {
            val info = all[current] ?: return null
            val parent = parentOf(current)
            current = when {
                info.isRemoved -> info.movedTo ?: parent
                parent != null && all.getValue(parent).isRemoved -> parent
                else -> return current
            }
        }
        return null
    }

    fun isShown(category: Category): Boolean = resolve(category) == category

    /** The same name twice in one place would be impossible to tell apart. */
    fun isNameTaken(name: String, parent: Category?, except: Category?): Boolean {
        val here = if (parent == null) all.values.filter { parentOf(it.category) == null && !it.isRemoved } else subsOf(parent)
        return here.any { it.category != except && it.name.trim().equals(name.trim(), ignoreCase = true) }
    }

    companion object {
        /** The app decides these itself, so they cannot be changed. */
        private val FIXED = setOf(Category.FEES, Category.UNSORTED, Category.INCOME, Category.NOT_SPENDING)

        fun isFixed(category: Category) = category in FIXED

        private val BUILT_IN = listOf(
            CategoryInfo(Category.GROCERIES, "Groceries", "ORANGE", "grocery"),
            CategoryInfo(Category.EATING_OUT, "Eating out", "ORANGE", "restaurant"),
            CategoryInfo(Category.TRANSPORT, "Transport", "GREEN", "directions_bus"),
            CategoryInfo(Category.HOME, "Rent and home", "BLUE", "home"),
            CategoryInfo(Category.BILLS, "Bills", "BLUE", "receipt_long"),
            CategoryInfo(Category.AIRTIME, "Airtime and data", "BLUE", "smartphone"),
            CategoryInfo(Category.SHOPPING, "Shopping", "GOLD", "shopping_bag"),
            CategoryInfo(Category.HEALTH, "Health", "PURPLE", "medical_services"),
            CategoryInfo(Category.EDUCATION, "Education", "PURPLE", "school"),
            CategoryInfo(Category.FAMILY, "Family and friends", "PINK", "group"),
            CategoryInfo(Category.PEOPLE, "Sent to people", "PURPLE", "send"),
            CategoryInfo(Category.FUN, "Entertainment", "GOLD", "movie"),
            CategoryInfo(Category.SAVINGS, "Savings and equb", "TEAL", "savings"),
            CategoryInfo(Category.GIVING, "Gifts and giving", "PINK", "redeem"),
            CategoryInfo(Category.OTHER, "Other", "GREY", "category"),
            CategoryInfo(Category.CASH, "Cash withdrawals", "TEAL", "payments"),
            CategoryInfo(Category.FEES, "Bank fees", "TEAL", "account_balance"),
            CategoryInfo(Category.UNSORTED, "Not sorted", "NONE", "question_mark"),
            CategoryInfo(Category.INCOME, "Money received", "NONE", "south_west"),
            CategoryInfo(Category.NOT_SPENDING, "Own transfers and refunds", "NONE", "sync_alt"),
        )
    }
}
