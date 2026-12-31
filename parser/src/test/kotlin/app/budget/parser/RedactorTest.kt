package app.budget.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RedactorTest {
    private val message = "Dear Abebe Kebede You have successfully transferred ETB 1,000.00 from account 1**1234 to account " +
        "1**9876 (Sara Alemu/north Cafe &c). Ref FT25001ABCDE https://mbreciept.cbe.com.et/A1-abCDefGHij for feedback"

    @Test
    fun `hides numbers and references and links`() {
        assertEquals(
            "Dear Abebe Kebede You have successfully transferred ETB 0,000.00 from account 0**0000 to account " +
                "0**0000 (Sara Alemu/north Cafe &c). Ref XX00000XXXXX https://mbreciept.cbe.com.et/… for feedback",
            Redactor.hideNumbers(message),
        )
    }

    @Test
    fun `outline drops every name and amount`() {
        val outline = Redactor.outline(message)
        listOf("Abebe", "Kebede", "Sara", "Alemu", "north", "Cafe", "1234", "9876", "1,000", "FT25", "abCD").forEach {
            assertFalse(it in outline, "$it is still in: $outline")
        }
        assertTrue("You have successfully transferred ETB 0 from account 0 to account 0" in outline, outline)
    }

    @Test
    fun `outline is the same for messages with the same layout`() {
        assertEquals(
            Redactor.outline("Dear Abebe, you paid ETB 5.00 to Sara Alemu Tesfaye."),
            Redactor.outline("Dear Hana, you paid ETB 1,250.75 to Dawit."),
        )
    }

    @Test
    fun `report has counts but no private details`() {
        val unknown = "Dear Abebe, ETB 77.00 was paid to Sara Alemu from 1**1234 https://a.et/secret"
        val report = Report.write(
            "1", listOf(BankReport(Bank.CBE, Ledger.build(listOf(Reading.NeedsReview)), listOf(unknown, unknown), emptyList())),
        )
        assertTrue("2x Dear _, ETB 0 was paid to _ from 0" in report, report)
        listOf("Abebe", "Sara", "77", "1234", "secret").forEach { assertFalse(it in report, "$it is still in: $report") }
    }
}
