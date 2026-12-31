package app.budget.parser

import app.budget.parser.Sorter.principal
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** One month's money, by category. */
class MonthSummary(val month: YearMonth, val sorted: List<Sorted>, private val categories: Categories = Categories()) {
    /** Subcategories are apart from their category. Fees count under [Category.FEES], whatever the payment was for. */
    val amounts: Map<Category, Long> = buildMap {
        sorted.forEach { item ->
            val transaction = item.movement.transaction
            val isTransferIn = transaction.direction == Direction.IN && item.category == Category.NOT_SPENDING
            // Both sides of an own transfer are listed, but the amount moved only once.
            if (!isTransferIn) merge(item.category, transaction.principal, Long::plus)
            if (transaction.direction == Direction.OUT) merge(Category.FEES, transaction.fees, Long::plus)
        }
    }.filterValues { it != 0L }

    val spent: Long = amounts.filterKeys { it.isSpending }.values.sum()
    val received: Long = amounts[Category.INCOME] ?: 0

    /** With its subcategories. */
    fun total(category: Category): Long = categories.withSubs(category).sumOf { amounts[it] ?: 0 }

    /** Newest first, with those of its subcategories. */
    fun of(category: Category): List<Sorted> = of(categories.withSubs(category))

    /** Newest first. */
    fun of(wanted: Set<Category>): List<Sorted> = sorted.filter {
        if (Category.FEES in wanted) {
            it.movement.transaction.direction == Direction.OUT && it.movement.transaction.fees > 0
        } else {
            it.category in wanted
        }
    }.sortedByDescending { it.movement.time }

    companion object {
        fun byMonth(sorted: List<Sorted>, zone: ZoneId, categories: Categories = Categories()): Map<YearMonth, MonthSummary> =
            sorted.groupBy { YearMonth.from(Instant.ofEpochMilli(it.movement.time).atZone(zone)) }
                .mapValues { (month, items) -> MonthSummary(month, items, categories) }
    }
}
