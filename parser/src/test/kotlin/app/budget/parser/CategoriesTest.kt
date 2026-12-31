package app.budget.parser

import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CategoriesTest {
    private val taxi = Category("taxi")
    private val pets = Category("pets")

    private fun info(category: Category, parent: Category? = null, removed: Boolean = false, movedTo: Category? = null) =
        CategoryInfo(category, category.id, "GREEN", "star", parent, removed, movedTo)

    private fun removed(category: Category, movedTo: Category? = null) = info(category, removed = true, movedTo = movedTo)

    private fun paid(id: Long, chosen: Category?, who: String? = null) =
        Movement(id, Transaction(Bank.CBE, Direction.OUT, id * 100, 0, null, null, "1", who, "test"), 0, chosen)

    @Test
    fun `adds and renames`() {
        val categories = Categories(listOf(info(pets), info(taxi, Category.TRANSPORT), info(Category.HEALTH)))
        assertTrue(pets in categories.main.map { it.category })
        assertFalse(taxi in categories.main.map { it.category })
        assertEquals("HEALTH", categories.of(Category.HEALTH).name)
        assertEquals(setOf(Category.TRANSPORT, taxi), categories.withSubs(Category.TRANSPORT))
        assertEquals(Categories().main.map { it.category } + pets, categories.main.map { it.category })
    }

    @Test
    fun `a removed category leads its payments on`() {
        fun resolved(category: Category, vararg changes: CategoryInfo) = Categories(changes.toList()).resolve(category)
        assertEquals(Category.OTHER, resolved(pets, removed(pets, Category.OTHER)))
        assertEquals(null, resolved(pets, removed(pets)))
        assertEquals(null, resolved(pets))
        // Through several removals.
        assertEquals(Category.FUN, resolved(pets, removed(pets, Category.OTHER), removed(Category.OTHER, Category.FUN)))
        // A subcategory falls back to its category, and follows it when that is removed.
        assertEquals(Category.TRANSPORT, resolved(taxi, info(taxi, Category.TRANSPORT, removed = true)))
        assertEquals(pets, resolved(taxi, info(taxi, Category.TRANSPORT), info(pets), removed(Category.TRANSPORT, pets)))
        assertEquals(null, resolved(pets, removed(pets, Category.OTHER), removed(Category.OTHER, pets)))
    }

    @Test
    fun `built in special categories cannot be changed`() {
        val categories = Categories(listOf(removed(Category.UNSORTED), info(Category.FEES), info(taxi, Category.INCOME)))
        assertEquals("Not sorted" to "Bank fees", categories.of(Category.UNSORTED).name to categories.of(Category.FEES).name)
        assertEquals(null, categories.parentOf(taxi))
    }

    @Test
    fun `there is one level of subcategories`() {
        val categories = Categories(listOf(info(taxi, Category.TRANSPORT), info(pets, taxi)))
        assertEquals(null, categories.parentOf(pets))
        assertTrue(categories.isShown(pets))
    }

    @Test
    fun `names repeat only in different places`() {
        val categories = Categories(listOf(info(taxi, Category.TRANSPORT)))
        assertTrue(categories.isNameTaken(" groceries", null, null))
        assertFalse(categories.isNameTaken("Groceries", null, Category.GROCERIES))
        assertTrue(categories.isNameTaken("Taxi", Category.TRANSPORT, null))
        assertFalse(categories.isNameTaken("Taxi", null, null))
    }

    @Test
    fun `payments follow removed and restored categories`() {
        val movements = listOf(paid(1, pets), paid(2, null, "Rex"), paid(3, null, "City Pharmacy"))
        fun sorted(vararg changes: CategoryInfo) =
            Sorter.sort(movements, mapOf("rex" to pets), Categories(changes.toList())).map { it.category }
        assertEquals(listOf(pets, pets, Category.HEALTH), sorted(info(pets)))
        assertEquals(
            listOf(Category.FAMILY, Category.FAMILY, Category.OTHER),
            sorted(removed(pets, Category.FAMILY), removed(Category.HEALTH, Category.OTHER)),
        )
        assertEquals(List(3) { Category.UNSORTED }, sorted(removed(pets), removed(Category.HEALTH)))
    }

    @Test
    fun `a category counts its subcategories once`() {
        val categories = Categories(listOf(info(taxi, Category.TRANSPORT)))
        val sorted = Sorter.sort(listOf(paid(1, taxi), paid(2, Category.TRANSPORT), paid(4, Category.FUN)), emptyMap(), categories)
        val month = MonthSummary(YearMonth.of(1970, 1), sorted, categories)
        assertEquals(listOf(3_00L, 1_00L, 7_00L), listOf(month.total(Category.TRANSPORT), month.total(taxi), month.spent))
        assertEquals(2_00L, month.amounts[Category.TRANSPORT])
        assertEquals(2 to 1, month.of(Category.TRANSPORT).size to month.of(taxi).size)
    }
}
