package app.budget.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SendersTest {
    private val assignments = mapOf(
        Bank.TELEBIRR to setOf("127"),
        Bank.CBE to setOf("CBE"),
    )

    @Test
    fun `finds the bank for its exact sender`() {
        assertEquals(Bank.TELEBIRR, Senders.bankFor("127", assignments))
        assertEquals(Bank.CBE, Senders.bankFor(" cbe ", assignments))
    }

    @Test
    fun `treats other spellings as the same sender`() {
        val zemen = mapOf(Bank.ZEMEN to setOf("Zemen Bank"))
        listOf("ZEMEN BANK", "ZemenBank", "Zemen Bank ", "Zemen\u00A0Bank", "Zemen-Bank", "\u200BZemen Bank").forEach {
            assertEquals(Bank.ZEMEN, Senders.bankFor(it, zemen), it)
        }
        assertNull(Senders.bankFor("Zemen Bank 2", zemen))
    }

    @Test
    fun `ignores senders that only contain a bank sender`() {
        assertNull(Senders.bankFor("+251912712345", assignments))
        assertNull(Senders.bankFor("0911127000", assignments))
        assertNull(Senders.bankFor("CBEBirr", assignments))
        assertNull(Senders.bankFor("", assignments))
    }

    @Test
    fun `suggests only banks found in the inbox`() {
        val suggested = Senders.suggest(listOf("127", "DashenBank", "+251912712345", "Unknown"))
        assertEquals(
            mapOf(Bank.TELEBIRR to setOf("127"), Bank.DASHEN to setOf("DashenBank")),
            suggested,
        )
    }

    @Test
    fun `suggestions never override a choice`() {
        val chosen = mapOf(Bank.CBE to emptySet(), Bank.ZEMEN to setOf("BOA"))
        assertEquals(
            chosen + (Bank.TELEBIRR to setOf("127")),
            Senders.withSuggestions(chosen, listOf("CBE", "BOA", "127")),
        )
    }

    @Test
    fun `finds other senders that resemble a bank`() {
        val inUse = mapOf(Bank.ZEMEN to setOf("Zemen Bank"))
        assertEquals(
            listOf("Zemen Info", "Zemen"),
            Senders.similar(Bank.ZEMEN, inUse, listOf("Zemen Bank", "Zemen Info", "CBE", "Zemen")),
        )
    }

    @Test
    fun `separates people from businesses`() {
        assertTrue(Senders.looksLikePerson("+251 91 271 2345"))
        assertTrue(Senders.looksLikePerson("0911127000"))
        assertFalse(Senders.looksLikePerson("127"))
        assertFalse(Senders.looksLikePerson("Zemen Bank"))
        assertFalse(Senders.looksLikePerson("CBE"))
    }
}
