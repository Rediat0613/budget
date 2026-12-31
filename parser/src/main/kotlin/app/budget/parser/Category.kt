package app.budget.parser

/**
 * What a payment was for. The id is saved in the database and in backups, so never change one here.
 * Names, icons and subcategories are in [Categories], because the user can change them.
 */
@JvmInline
value class Category(val id: String) {
    val isSpending: Boolean get() = this != INCOME && this != NOT_SPENDING

    /** Whether the user can give this category to a payment in that [direction]. */
    fun fits(direction: Direction): Boolean = when {
        this == NOT_SPENDING -> true
        direction == Direction.IN -> this == INCOME
        else -> isSpending && this != FEES && this != UNSORTED
    }

    override fun toString() = id

    companion object {
        val GROCERIES = Category("GROCERIES")
        val EATING_OUT = Category("EATING_OUT")
        val TRANSPORT = Category("TRANSPORT")
        val HOME = Category("HOME")
        val BILLS = Category("BILLS")
        val AIRTIME = Category("AIRTIME")
        val SHOPPING = Category("SHOPPING")
        val HEALTH = Category("HEALTH")
        val EDUCATION = Category("EDUCATION")
        val FAMILY = Category("FAMILY")
        val FUN = Category("FUN")

        /** Transfers to a named person. What they were for is not in the message. */
        val PEOPLE = Category("PEOPLE")
        val SAVINGS = Category("SAVINGS")
        val GIVING = Category("GIVING")
        val OTHER = Category("OTHER")
        val CASH = Category("CASH")

        /** Charges are split from the payment they came with. */
        val FEES = Category("FEES")
        val UNSORTED = Category("UNSORTED")
        val INCOME = Category("INCOME")
        val NOT_SPENDING = Category("NOT_SPENDING")
    }
}
