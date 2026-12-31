package app.budget.parser

import app.budget.parser.Direction.IN
import app.budget.parser.Direction.OUT
import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerTest {
    private fun tx(
        direction: Direction, total: Long, balance: Long?, account: String? = "1", fees: Long = 0, reference: String? = null,
    ) = Reading.Recognised(Transaction(Bank.CBE, direction, total, fees, balance, reference, account, null, "test"))

    private fun Ledger.summary() = Triple(checked, matched, mismatches)

    @Test
    fun `follows each account separately`() {
        val ledger = Ledger.build(
            listOf(
                tx(IN, 100, 1000), tx(IN, 5, 50, "2"), tx(OUT, 200, 800),
                tx(OUT, 10, -70_000), tx(OUT, 10, 40, "2"),
            ),
        )
        assertEquals(Triple(3, 2, mapOf(Mismatch.LOWER to 1)), ledger.summary())
    }

    @Test
    fun `carries messages without a balance to the next one`() {
        val ledger = Ledger.build(listOf(tx(IN, 100, 1000), tx(OUT, 120, null, null), tx(OUT, 30, 850)))
        assertEquals(Triple(2, 2, emptyMap()), ledger.summary())
    }

    @Test
    fun `counts two messages about one payment once`() {
        val ledger = Ledger.build(
            listOf(
                tx(IN, 100, 1000), tx(OUT, 50, 950), tx(OUT, 50, 950),
                tx(OUT, 10, 940, reference = "A"), tx(OUT, 20, 920), tx(OUT, 10, 940, reference = "A"),
            ),
        )
        assertEquals(2, ledger.repeats)
        assertEquals(listOf(0, 1, 3, 4), ledger.entries.map { it.index })
        assertEquals(Triple(3, 3, emptyMap()), ledger.summary())
    }

    @Test
    fun `keeps equal payments that really happened twice`() {
        val ledger = Ledger.build(listOf(tx(OUT, 50, 950), tx(OUT, 50, 900), tx(IN, 50, 950), tx(OUT, 50, 900)))
        assertEquals(0, ledger.repeats)
        assertEquals(Triple(3, 3, emptyMap()), ledger.summary())
    }

    @Test
    fun `checks messages that share a balance together`() {
        // A payment and its charge sent as two texts, both stating the balance after both.
        listOf(listOf(1000_00L, 40_00L), listOf(40_00L, 1000_00L)).forEach { (first, second) ->
            val ledger = Ledger.build(listOf(tx(IN, 1, 5000_00), tx(OUT, first, 3960_00), tx(OUT, second, 3960_00)))
            assertEquals(Triple(2, 2, emptyMap()), ledger.summary())
            assertEquals(0, ledger.repeats)
            assertEquals(1040_00L, ledger.entries.drop(1).sumOf { it.transaction.total })
        }
    }

    @Test
    fun `keeps two equal payments when the balance shows both`() {
        val ledger = Ledger.build(listOf(tx(IN, 1, 1000_00), tx(OUT, 100_00, 800_00), tx(OUT, 100_00, 800_00)))
        assertEquals(0, ledger.repeats)
        assertEquals(Triple(2, 2, emptyMap()), ledger.summary())
    }

    @Test
    fun `a payment and a charge may share one reference`() {
        val ledger = Ledger.build(
            listOf(tx(IN, 1, 1000_00), tx(OUT, 100_00, 895_00, reference = "A"), tx(OUT, 5_00, 895_00, reference = "A")),
        )
        assertEquals(0, ledger.repeats)
        assertEquals(Triple(2, 2, emptyMap()), ledger.summary())
    }

    @Test
    fun `counts small charges the message left out`() {
        val ledger = Ledger.build(
            listOf(tx(IN, 1, 1000_00), tx(OUT, 111_50, 888_00, fees = 11_50), tx(OUT, 100_00, 500_00), tx(IN, 5_00, 504_50)),
        )
        assertEquals(1, ledger.adjusted)
        assertEquals(0, ledger.matched)
        val payment = ledger.entries[1]
        assertEquals(Triple(112_00L, 12_00L, 50L), Triple(payment.transaction.total, payment.transaction.fees, payment.unstatedFees))
        // A large difference is a missing message, and money received does not carry hidden charges.
        assertEquals(mapOf(Mismatch.LOWER to 2), ledger.mismatches)
    }

    @Test
    fun `allows a small charge for each payment that shares a balance`() {
        val ledger = Ledger.build(
            listOf(tx(IN, 1, 1000_00), tx(OUT, 100_00, 680_00), tx(OUT, 200_00, 680_00), tx(OUT, 100_00, 560_00)),
        )
        // ETB 20 for two payments is explained. ETB 20 for one is not.
        assertEquals(2, ledger.adjusted)
        assertEquals(320_00L, ledger.entries.subList(1, 3).sumOf { it.transaction.total })
        assertEquals(mapOf(Mismatch.LOWER to 1), ledger.mismatches)
    }

    @Test
    fun `tells shuffled messages from a missing one`() {
        fun clues(vararg readings: Reading) = Ledger.build(readings.toList()).clues["test"]
        // Really 900, 850, 650, 640, but the third arrived first.
        assertEquals(
            mapOf("lower by something else, evened out nearby" to 2),
            clues(tx(IN, 1, 1000_00), tx(OUT, 200_00, 650_00), tx(OUT, 100_00, 900_00), tx(OUT, 50_00, 850_00), tx(OUT, 10_00, 640_00)),
        )
        assertEquals(
            mapOf("lower by something else" to 1),
            clues(tx(IN, 1, 1000_00), tx(OUT, 100_00, 900_00), tx(OUT, 50_00, 650_00), tx(OUT, 10_00, 640_00)),
        )
    }

    @Test
    fun `counts a second message once even if only one includes the fee`() {
        val ledger = Ledger.build(listOf(tx(IN, 1, 1000_00), tx(OUT, 105_75, 894_25, fees = 5_75), tx(OUT, 100_00, 894_25)))
        assertEquals(1, ledger.repeats)
        assertEquals(2, ledger.entries.size)
    }

    @Test
    fun `describes differences without showing large amounts`() {
        val ledger = Ledger.build(
            listOf(tx(IN, 1, 100_00), tx(IN, 10_00, 105_00), tx(OUT, 10_00, 115_00), tx(OUT, 5_00, 9000_00)),
        ) { index -> if (index < 2) "2025" else "2026" }
        assertEquals(
            mapOf("test" to mapOf("lower by ETB 5.00" to 1, "direction looks reversed" to 1, "higher by something else" to 1)),
            ledger.clues,
        )
        assertEquals(mapOf("2025" to PeriodResult(1, 0), "2026" to PeriodResult(2, 0)), ledger.periods)
    }

    @Test
    fun `explains why a balance does not follow`() {
        fun reasons(vararg readings: Reading) = Ledger.build(readings.toList()).mismatches
        assertEquals(mapOf(Mismatch.AFTER_UNREAD to 1), reasons(tx(IN, 1, 100), Reading.NeedsReview, tx(OUT, 10, 50)))
        assertEquals(mapOf(Mismatch.HIGHER to 1), reasons(tx(IN, 1, 100), tx(OUT, 10, 500)))
        // Really 100, then 80, then 60, but the last two arrived swapped.
        assertEquals(
            mapOf(Mismatch.LOWER to 1, Mismatch.OUT_OF_ORDER to 1),
            reasons(tx(IN, 1, 100_00), tx(OUT, 20_00, 60_00), tx(OUT, 20_00, 80_00)),
        )
    }
}
