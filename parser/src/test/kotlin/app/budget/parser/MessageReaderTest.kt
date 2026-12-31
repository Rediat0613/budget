package app.budget.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MessageReaderTest {
    @Test
    fun `reads every known format`() {
        val problems = samples.mapNotNull { sample ->
            val actual = (MessageReader.read(sample.bank, sample.message) as? Reading.Recognised)?.transaction
            val expected = Transaction(
                bank = sample.bank,
                direction = sample.direction,
                total = santim(sample.total),
                fees = santim(sample.fees),
                balanceAfter = sample.balance?.let(::santim),
                reference = sample.reference,
                account = sample.account,
                counterparty = sample.counterparty,
                pattern = actual?.pattern.orEmpty(),
            )
            if (actual == expected) null else "\n${sample.message}\n  expected $expected\n  actual   $actual"
        }
        assertTrue(problems.isEmpty(), "${problems.size} wrong:${problems.joinToString("")}")
    }

    @Test
    fun `every pattern is used by some message`() {
        val used = samples.mapNotNull {
            (MessageReader.read(it.bank, it.message) as? Reading.Recognised)?.transaction?.let { t -> t.bank to t.pattern }
        }.toSet()
        val unused = messagePatterns.map { it.bank to it.name }.distinct() - used
        assertTrue(unused.isEmpty(), "Unused: $unused")
    }

    @Test
    fun `does not mistake codes and adverts for transactions`() {
        listOf(
            "Your OTP is 123456 for payment of ETB 500.00. Do not share it.",
            "123456 is your one-time password to transfer ETB 100.",
            "Enjoy our new savings product with 7% interest!",
            "Dear Customer You have received ETB 5.00 airtime from 0900000000 on 01/01/2026 10:00:00.",
            "Happy new year from CBE.",
            "",
        ).forEach { assertEquals(Reading.NotATransaction, MessageReader.read(Bank.CBE, it), it) }
    }

    @Test
    fun `asks for review when money moved in an unknown format`() {
        assertEquals(
            Reading.NeedsReview,
            MessageReader.read(Bank.CBE, "ETB 500.00 was paid from your account using a brand new format."),
        )
        assertEquals(
            Reading.NeedsReview,
            MessageReader.read(Bank.AWASH, "ETB 5.00 was sent in a new way. Your balance is ETB 9.00. Never share your OTP."),
        )
        assertEquals(
            Reading.NeedsReview,
            MessageReader.read(Bank.TELEBIRR, "Your transaction for airtime request with receipt number CA1 of ETB 5 was reversed to your account."),
        )
    }

    @Test
    fun `stays quick on long unmatched messages`() {
        val hostile = "Account 1*1 debited with ETB 1 service charge of ETB 1 transferred ETB 1 to A ( ".repeat(20)
        val start = System.nanoTime()
        Bank.entries.forEach { MessageReader.read(it, hostile) }
        val millis = (System.nanoTime() - start) / 1_000_000
        assertTrue(millis < 5_000, "took $millis ms")
    }

    @Test
    fun `money keeps exact santim`() {
        assertEquals(123450, Money.parseSantim("1,234.50"))
        assertEquals(10000, Money.parseSantim("100."))
        assertEquals(50, Money.parseSantim("0.5"))
        assertEquals(null, Money.parseSantim("1.2.3"))
        assertEquals(null, Money.parseSantim(",."))
        assertEquals("ETB 1,234,567.05", Money.format(123456705))
        assertEquals("-ETB 100.00", Money.format(-10000))
    }

    private fun santim(text: String): Long = assertIs<Long>(Money.parseSantim(text))
}
