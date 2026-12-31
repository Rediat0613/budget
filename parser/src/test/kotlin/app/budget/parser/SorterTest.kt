package app.budget.parser

import app.budget.parser.Direction.IN
import app.budget.parser.Direction.OUT
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class SorterTest {
    private val minute = 60_000L
    private var nextId = 1L

    private fun move(
        direction: Direction, total: Long, minutes: Long = 0, bank: Bank = Bank.CBE, fees: Long = 0,
        who: String? = null, pattern: String = "test", account: String? = "1", chosen: Category? = null,
    ) = Movement(
        nextId++, Transaction(bank, direction, total, fees, null, null, account, who, pattern), minutes * minute, chosen,
    )

    private fun categories(vararg movements: Movement, rules: Map<String, Category> = emptyMap()) =
        Sorter.sort(movements.toList(), rules).map { it.category }

    @Test
    fun `matches a transfer between own banks and ignores its fee`() {
        assertEquals(
            listOf(Category.NOT_SPENDING, Category.NOT_SPENDING),
            categories(move(OUT, 501_00, 0, fees = 1_00), move(IN, 500_00, 3, Bank.TELEBIRR)),
        )
        // The arrival message may come first.
        assertEquals(
            listOf(Category.NOT_SPENDING, Category.NOT_SPENDING),
            categories(move(IN, 500_00, 0, Bank.TELEBIRR), move(OUT, 500_00, 2)),
        )
    }

    @Test
    fun `does not match other amounts or times or the same account`() {
        val apart = listOf(Category.UNSORTED, Category.INCOME)
        assertEquals(apart, categories(move(OUT, 500_00), move(IN, 499_00, 1, Bank.TELEBIRR)))
        assertEquals(apart, categories(move(OUT, 500_00), move(IN, 500_00, 61, Bank.TELEBIRR)))
        assertEquals(apart, categories(move(OUT, 500_00), move(IN, 500_00, 1)))
        assertEquals(apart, categories(move(OUT, 500_00), move(IN, 500_00, 1, account = null)))
        assertEquals(
            listOf(Category.NOT_SPENDING, Category.NOT_SPENDING),
            categories(move(OUT, 500_00), move(IN, 500_00, 1, account = "2")),
        )
    }

    @Test
    fun `waits a day when the message names the other bank`() {
        val matched = listOf(Category.NOT_SPENDING, Category.NOT_SPENDING)
        val apart = listOf(Category.UNSORTED, Category.INCOME)
        assertEquals(matched, categories(move(OUT, 500_00), move(IN, 500_00, 600, Bank.TELEBIRR, who = "Commercial Bank of Ethiopia")))
        assertEquals(apart, categories(move(OUT, 500_00), move(IN, 500_00, 600, Bank.TELEBIRR, who = "Zemen Bank")))
        assertEquals(apart, categories(move(OUT, 500_00), move(IN, 500_00, 1500, Bank.TELEBIRR, who = "Commercial Bank of Ethiopia")))
    }

    @Test
    fun `pairs each transfer once and takes the closest`() {
        assertEquals(
            listOf(Category.UNSORTED, Category.NOT_SPENDING, Category.NOT_SPENDING),
            categories(move(OUT, 500_00, 0), move(OUT, 500_00, 20), move(IN, 500_00, 21, Bank.TELEBIRR)),
        )
    }

    @Test
    fun `a returned payment is not spending`() {
        assertEquals(
            listOf(Category.CASH, Category.NOT_SPENDING, Category.NOT_SPENDING),
            categories(
                move(OUT, 300_00, 0, pattern = "Zemen ATM Withdrawal"),
                move(OUT, 303_00, 5, fees = 3_00, pattern = "Zemen ATM Withdrawal"),
                move(IN, 300_00, 9, pattern = "Zemen Withdrawal Reversed"),
            ),
        )
        assertEquals(listOf(Category.NOT_SPENDING), categories(move(IN, 90_00, pattern = "Telebirr Reversal")))
    }

    @Test
    fun `choices beat rules and rules beat guesses`() {
        val rules = mapOf("cafe one" to Category.FUN, "kebede a" to Category.FAMILY)
        assertEquals(
            listOf(Category.HEALTH, Category.FUN, Category.FAMILY, Category.EATING_OUT, Category.FAMILY),
            categories(
                move(OUT, 1, who = "Cafe One", chosen = Category.HEALTH),
                move(OUT, 2, who = " CAFE  One"),
                move(OUT, 3, who = "Kebede A(2519****0000)"),
                move(OUT, 4, who = "Cafe Two"),
                move(OUT, 500_00, who = "Kebede A"),
                rules = rules,
            ),
        )
        // A payment the user sorted is not taken for an own transfer.
        assertEquals(
            listOf(Category.FAMILY, Category.INCOME),
            categories(move(OUT, 500_00, who = "Kebede A"), move(IN, 500_00, 1, Bank.TELEBIRR), rules = rules),
        )
        // A rule about paying someone says nothing about being paid by them.
        assertEquals(listOf(Category.INCOME), categories(move(IN, 5, who = "Kebede A"), rules = rules))
    }

    @Test
    fun `guesses only from clear words`() {
        fun guess(pattern: String, who: String? = null) = categories(move(OUT, 1, pattern = pattern, who = who)).single()
        assertEquals(Category.AIRTIME, guess("Telebirr debit for package", "Daily 1GB"))
        assertEquals(Category.BILLS, guess("Telebirr Bill Payment", "123"))
        assertEquals(Category.EDUCATION, guess("Telebirr Bill Payment", "School One"))
        assertEquals(Category.CASH, guess("Zemen Made From Account", "ATM cash withdrawal"))
        assertEquals(Category.PEOPLE, guess("Telebirr P2P Transfer with Service Fee", "Martha Marketos"))
        assertEquals(Category.EATING_OUT, guess("CBE Account Transfer", "Marta Cafe"))
        assertEquals(Category.UNSORTED, guess("Telebirr P2P Transfer"))
        assertEquals(Category.UNSORTED, guess("Telebirr Merchant Purchase", "Marta Trading"))
        assertEquals(Category.UNSORTED, guess("CBE Debit with Account"))
    }

    @Test
    fun `a message that is only a charge is a bank fee`() {
        val charge = move(OUT, 5_75, fees = 5_75)
        assertEquals(listOf(Category.FEES), categories(charge))
        val month = MonthSummary(YearMonth.of(1970, 1), Sorter.sort(listOf(charge), emptyMap()))
        assertEquals(mapOf(Category.FEES to 5_75L), month.amounts)
    }

    @Test
    fun `finds transfers that nearly match`() {
        val sorted = Sorter.sort(
            listOf(
                move(OUT, 500_00, 0, pattern = "a"), move(IN, 500_00, 300, Bank.ZEMEN, pattern = "b"),
                move(OUT, 702_00, 3000, pattern = "a"), move(IN, 700_00, 3001, Bank.ZEMEN, pattern = "c"),
                move(IN, 12_00, 3001, Bank.ZEMEN, pattern = "d"),
            ),
            emptyMap(),
        )
        assertEquals(
            mapOf("a -> b, same amount within a day" to 1, "a -> c, nearly the same amount" to 1),
            Sorter.nearMisses(sorted),
        )
    }

    @Test
    fun `adds up a month`() {
        val sorted = Sorter.sort(
            listOf(
                move(OUT, 105_00, fees = 5_00, who = "Cafe One"), move(OUT, 50_00),
                move(OUT, 501_00, 100, fees = 1_00), move(IN, 500_00, 101, Bank.TELEBIRR),
                move(IN, 900_00, 200), move(OUT, 7_00, 60 * 24 * 40),
            ),
            emptyMap(),
        )
        val months = MonthSummary.byMonth(sorted, ZoneId.of("Africa/Addis_Ababa"))
        assertEquals(setOf(YearMonth.of(1970, 1), YearMonth.of(1970, 2)), months.keys)
        val january = months.getValue(YearMonth.of(1970, 1))
        assertEquals(
            mapOf(
                Category.EATING_OUT to 100_00L, Category.FEES to 6_00L, Category.UNSORTED to 50_00L,
                Category.NOT_SPENDING to 500_00L, Category.INCOME to 900_00L,
            ),
            january.amounts,
        )
        assertEquals(156_00L to 900_00L, january.spent to january.received)
        assertEquals(listOf(5_00L, 1_00L), january.of(Category.FEES).map { it.movement.transaction.fees }.sortedDescending())
    }

    @Test
    fun `every month starts at local midnight`() {
        // 22:00 UTC on 31 January is already 1 February in Addis Ababa.
        val late = Movement(1, move(OUT, 1).transaction, java.time.Instant.parse("2026-01-31T22:00:00Z").toEpochMilli())
        val months = MonthSummary.byMonth(Sorter.sort(listOf(late), emptyMap()), ZoneId.of("Africa/Addis_Ababa"))
        assertEquals(setOf(YearMonth.of(2026, 2)), months.keys)
    }
}
