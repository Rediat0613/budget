package app.budget.et

import androidx.test.platform.app.InstrumentationRegistry
import app.budget.parser.Bank
import app.budget.parser.Category
import app.budget.parser.CategoryInfo
import app.budget.parser.Reading
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Uses its own database, never the app's. */
class MessageDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "test-${UUID.randomUUID()}.db"
    private val file = context.getDatabasePath(name)
    private val senders = mapOf(Bank.CBE to setOf("CBE"))
    private var open: MessageDatabase? = null

    private val payment = "Dear Abebe your Account 1*****1234 has been debited with ETB 40.00. Your Current Balance is ETB 754.25. https://apps.cbe.com.et:100/?id=FT25001ABCDE12345678"
    private val unknown = "ETB 77.00 was paid to Sara Secretname in a brand new format"

    private fun message(body: String, time: Long, fromInbox: Boolean = true) =
        BankMessage(Bank.CBE, "CBE", body, time, fromInbox)

    private fun database(version: Int = 1): MessageDatabase {
        open?.close()
        return MessageDatabase(context, name, version).also { open = it }
    }

    @AfterTest
    fun cleanUp() {
        open?.close()
        context.deleteDatabase(name)
        context.deleteSharedPreferences("$name-key")
    }

    @Test
    fun keepsTransactionsAfterTheMessageIsGone() {
        database().save(listOf(message(payment, 5)))
        // Opened again with an empty inbox.
        val reopened = database()
        reopened.save(emptyList())
        val saved = reopened.load(senders).single()
        val transaction = assertIs<Reading.Recognised>(saved.reading).transaction
        assertEquals(listOf(40_00L, 754_25L), listOf(transaction.total, transaction.balanceAfter))
        assertEquals(listOf("FT25001ABCDE", "1234"), listOf(transaction.reference, transaction.account))
        assertEquals(null, saved.body)
    }

    @Test
    fun savesAMessageOnceAndTrustsTheInboxTime() {
        val database = database()
        database.save(listOf(message(payment, 9, fromInbox = false)))
        val id = database.load(senders).single().id
        database.save(listOf(message("$payment ", 7)))
        database.save(listOf(message(payment, 9, fromInbox = false)))
        assertEquals(listOf(id to 7L), database.load(senders).map { it.id to it.receivedAt })
    }

    @Test
    fun neverStoresCodesOrAdverts() {
        val database = database()
        val others = database.save(listOf(message("Your OTP is 123456", 1), message("Happy new year", 2)))
        assertEquals(2, others.size)
        assertEquals(0, database.load(senders).size)
    }

    @Test
    fun readsStoredMessagesAgainAfterAnUpdate() {
        database(version = 1).save(listOf(message(unknown, 1), message(payment, 2)))
        val updated = database(version = 2)
        updated.save(emptyList())
        val (first, second) = updated.load(senders)
        assertEquals(Reading.NeedsReview, first.reading)
        assertEquals(unknown, first.body)
        assertIs<Reading.Recognised>(second.reading)
    }

    @Test
    fun keepsWhatTheUserChoseWhenMessagesAreReadAgain() {
        val first = database(version = 1)
        first.save(listOf(message(payment, 1)))
        first.choose(first.load(senders).single().id, Category.HEALTH)
        first.setBudget(Category.HEALTH, 5_00)
        first.setRule("kebede", Category.FAMILY)
        val updated = database(version = 2)
        updated.save(listOf(message(payment, 1)))
        assertEquals(Category.HEALTH, updated.load(senders).single().chosen)
        updated.choose(updated.load(senders).single().id, null)
        updated.setBudget(Category.HEALTH, null)
        updated.setRule("kebede", null)
        assertEquals(null, updated.load(senders).single().chosen)
        assertEquals(Budgets() to emptyMap(), updated.budgets() to updated.rules())
    }

    @Test
    fun changesACategoryWithoutMovingIt() {
        val database = database()
        val first = CategoryInfo(Category("own-b"), "Pets", "PINK", "pets")
        val second = CategoryInfo(Category("own-a"), "Taxi", "GREEN", "local_taxi", parent = Category.TRANSPORT)
        database.saveCategory(first)
        Thread.sleep(5)
        database.saveCategory(second)
        val changed = first.copy(name = "Dogs", isRemoved = true, movedTo = Category.FAMILY)
        database.saveCategory(changed)
        assertEquals(listOf(changed, second), database().categories())
        database().saveCategory(first)
        assertEquals(listOf(first, second), database().categories())
    }

    @Test
    fun hidesMessagesFromSendersNoLongerChosen() {
        val database = database()
        database.save(listOf(message(payment, 1)))
        assertEquals(0, database.load(mapOf(Bank.CBE to setOf("Other"))).size)
        assertEquals(1, database.load(senders).size)
    }

    @Test
    fun fileIsUnreadableWithoutTheKey() {
        database().save(listOf(message(unknown, 1), message(payment, 2)))
        open?.close()
        val content = String(file.readBytes(), Charsets.ISO_8859_1)
        listOf("SQLite format", "Secretname", "FT25001ABCDE", "message_key", "CBE").forEach {
            assertFalse(it in content, "$it is readable in the file")
        }
        assertTrue(content.length > 1000)
    }

    @Test
    fun keepsTheFileWhenTheKeyIsWrongOrMissing() {
        database().save(listOf(message(payment, 1)))
        open?.close()
        val before = file.readBytes()
        val prefs = context.getSharedPreferences("$name-key", 0)
        val key = prefs.getString("wrapped", null)

        prefs.edit().clear().commit()
        assertFailsWith<LockedDataException> { database().load(senders) }

        // A file the key does not fit, as if it were damaged or swapped.
        prefs.edit().putString("wrapped", key).commit()
        file.writeBytes(ByteArray(before.size) { 7 })
        assertFailsWith<Exception> { database().load(senders) }
        assertTrue(file.exists(), "the file was deleted")
        assertEquals(before.size.toLong(), file.length())

        file.writeBytes(before)
        assertEquals(1, database().load(senders).size)
    }
}
