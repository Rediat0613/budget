package app.budget.et

import app.budget.parser.Bank
import app.budget.parser.Categories
import app.budget.parser.Category
import app.budget.parser.MonthSummary
import app.budget.parser.Movement
import app.budget.parser.Sorted
import app.budget.parser.SortedBy
import app.budget.parser.Sorter
import app.budget.parser.Sorter.principal
import java.time.YearMonth
import java.time.ZoneId

/** Monthly limits in santim. The one for all spending is [total]. */
data class Budgets(val total: Long? = null, val byCategory: Map<Category, Long> = emptyMap())

/** Everyone with this name who was paid, and whose payments are not sorted yet. */
class UnsortedPayee(val latest: Sorted, val count: Int, val total: Long)

/** Everything the spending screens show. */
class Spending(private val months: Map<YearMonth, MonthSummary>, val budgets: Budgets, val categories: Categories) {
    val firstMonth: YearMonth? = months.keys.minOrNull()

    fun of(month: YearMonth): MonthSummary = months[month] ?: MonthSummary(month, emptyList(), categories)

    /** Every month from the first one to this one. A null [category] is all spending. */
    fun byMonth(category: Category?): List<Pair<YearMonth, Long>> =
        generateSequence(firstMonth ?: YearMonth.now()) { it.plusMonths(1) }.takeWhile { it <= YearMonth.now() }
            .map { month -> month to of(month).let { if (category == null) it.spent else it.total(category) } }.toList()

    /** Payments in all months, with those of its subcategories. */
    fun count(category: Category): Int = months.values.sumOf { it.of(category).size }

    private fun byName(category: Category): List<UnsortedPayee> = months.values.flatMap { it.of(category) }
        .filter { Sorter.payeeKey(it.movement.transaction.counterparty) != null }
        .groupBy { Sorter.payeeKey(it.movement.transaction.counterparty) }.values
        .map { items ->
            UnsortedPayee(items.maxBy { it.movement.time }, items.size, items.sumOf { it.movement.transaction.principal })
        }
        .sortedWith(compareByDescending<UnsortedPayee> { it.count }.thenByDescending { it.total })

    /** From all months, most payments first. One choice sorts all of a person's payments. */
    val unsortedPayees: List<UnsortedPayee> = byName(Category.UNSORTED)

    /** The app only knows these went to a person. The user can say more, but does not have to. */
    val people: List<UnsortedPayee> = byName(Category.PEOPLE).filter { it.latest.by == SortedBy.AUTOMATIC }

    /** From all months, newest first. These can only be sorted one at a time. */
    val unsortedWithoutName: List<Sorted> = months.values.flatMap { it.of(Category.UNSORTED) }
        .filter { Sorter.payeeKey(it.movement.transaction.counterparty) == null }
        .sortedByDescending { it.movement.time }

    /** Names count once, because one choice sorts all their payments. */
    val toSort: Int = unsortedPayees.size + unsortedWithoutName.size

    val hasChoices: Boolean = months.values.any { month -> month.sorted.any { it.by == SortedBy.YOU || it.by == SortedBy.RULE } }

    /** Counts only, for the report. */
    fun report(): String = buildString {
        val sorted = months.values.flatMap { it.sorted }
        appendLine()
        appendLine("== SORTING")
        SortedBy.entries.forEach { by -> appendLine("${by.name.lowercase()}: ${sorted.count { it.by == by }}") }
        appendLine("charge only: ${sorted.count { it.category == Category.FEES }}")
        appendLine("sent to people: ${sorted.count { it.category == Category.PEOPLE }}")
        appendLine("names not sorted: ${unsortedPayees.size}, with ${unsortedPayees.sumOf { it.count }} payments")
        val near = Sorter.nearMisses(sorted)
        if (near.isNotEmpty()) appendLine("nearly own transfers:")
        near.entries.sortedByDescending { it.value }.forEach { (pair, count) -> appendLine("  ${count}x $pair") }
        fun counts(title: String, items: List<Sorted>) {
            if (items.isEmpty()) return
            appendLine(title)
            items.groupingBy { it.movement.transaction.pattern }.eachCount().entries.sortedByDescending { it.value }
                .forEach { (pattern, count) -> appendLine("  ${count}x $pattern") }
        }
        counts("not sorted:", sorted.filter { it.category == Category.UNSORTED })
        counts("counted as money received:", sorted.filter { it.category == Category.INCOME })
        counts("matched as own transfers or refunds:", sorted.filter { it.by == SortedBy.MATCH })
    }

    companion object {
        fun build(
            history: Map<Bank, BankHistory>,
            chosen: Map<Long, Category>,
            rules: Map<String, Category>,
            budgets: Budgets,
            categories: Categories,
        ): Spending {
            val movements = history.values.flatMap { it.transactions }
                .map { Movement(it.id, it.transaction, it.receivedAt, chosen[it.id]) }
            return Spending(
                MonthSummary.byMonth(Sorter.sort(movements, rules, categories), ZoneId.systemDefault(), categories),
                // A removed category keeps its budget, in case it comes back.
                budgets.copy(byCategory = budgets.byCategory.filterKeys(categories::isShown)),
                categories,
            )
        }
    }
}
