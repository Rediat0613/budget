package app.budget.et

import androidx.test.platform.app.InstrumentationRegistry
import app.budget.parser.Bank
import app.budget.parser.Category
import app.budget.parser.CategoryInfo
import app.budget.parser.Reading
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** Uses its own databases, never the app's. */
class BackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val senders = mapOf(Bank.CBE to setOf("CBE"))
    private val payment = "Dear Abebe your Account 1*****1234 has been debited with ETB 40.00. Your Current Balance is ETB 754.25. https://apps.cbe.com.et:100/?id=FT25001ABCDE12345678"
    private val unknown = "ETB 77.00 was paid to Sara Secretname in a brand new format"
    private val password = "ሰላም horse café battery"
    private val names = mutableListOf<String>()
    private val opened = mutableListOf<MessageDatabase>()

    private fun phone(): MessageDatabase {
        val name = "test-${UUID.randomUUID()}.db".also(names::add)
        return MessageDatabase(context, name, 1).also(opened::add)
    }

    @AfterTest
    fun cleanUp() {
        opened.forEach { it.close() }
        names.forEach {
            context.deleteDatabase(it)
            context.deleteSharedPreferences("$it-key")
        }
    }

    @Test
    fun movesEverythingToANewPhone() {
        val old = phone()
        old.save(listOf(BankMessage(Bank.CBE, "CBE", unknown, 1), BankMessage(Bank.CBE, "CBE", payment, 2)))
        val file = BackupFile.lock(BackupContent(99, senders, old.export()).toBytes(), password)

        val new = phone()
        val content = BackupContent.fromBytes(BackupFile.unlock(file, password))
        assertEquals(2, new.import(content.tables))
        assertEquals(99L, content.createdAt)
        assertEquals(senders, content.senders)

        val (before, after) = listOf(old, new).map { phone ->
            phone.load(senders).map { listOf(it.bank, it.receivedAt, it.body, it.reading) }
        }
        assertEquals(before, after)
        assertEquals(unknown, new.load(senders).first().body)
        assertIs<Reading.Recognised>(new.load(senders).last().reading)
        // Restoring twice, or reading the same message from the inbox, adds nothing.
        assertEquals(0, new.import(content.tables))
        new.save(listOf(BankMessage(Bank.CBE, "CBE", payment, 2)))
        assertEquals(2, new.load(senders).size)
    }

    @Test
    fun keepsChoicesRulesAndBudgets() {
        val messages = listOf(BankMessage(Bank.CBE, "CBE", payment, 1), BankMessage(Bank.CBE, "CBE", unknown, 2))
        val old = phone()
        old.save(messages)
        old.choose(old.load(senders).first().id, Category.HEALTH)
        old.setRule("cafe one", Category.FUN)
        old.setRule("kebede", Category.FAMILY)
        old.setBudget(null, 900_00)
        old.setBudget(Category.HEALTH, 100_00)
        val backup = BackupContent.fromBytes(BackupContent(1, senders, old.export()).toBytes())

        val empty = phone()
        empty.import(backup.tables)
        assertEquals(listOf(Category.HEALTH, null), empty.load(senders).map { it.chosen })
        assertEquals(old.rules(), empty.rules())
        assertEquals(Budgets(900_00, mapOf(Category.HEALTH to 100_00L)), empty.budgets())

        // A phone that has its own choices keeps them and gains the rest.
        val used = phone()
        used.save(messages)
        used.setRule("kebede", Category.GIVING)
        used.setBudget(null, 500_00)
        assertEquals(0, used.import(backup.tables))
        assertEquals(Category.HEALTH, used.load(senders).first().chosen)
        assertEquals(mapOf("cafe one" to Category.FUN, "kebede" to Category.GIVING), used.rules())
        assertEquals(Budgets(500_00, mapOf(Category.HEALTH to 100_00L)), used.budgets())
        used.choose(used.load(senders).first().id, Category.OTHER)
        used.import(backup.tables)
        assertEquals(Category.OTHER, used.load(senders).first().chosen)
    }

    @Test
    fun keepsOwnAndRemovedCategories() {
        val pets = CategoryInfo(Category("own-1"), "Pets", "PINK", "pets")
        val fun_ = CategoryInfo(Category.FUN, "Films", "GOLD", "movie", isRemoved = true, movedTo = pets.category)
        val taxi = CategoryInfo(Category("own-2"), "Taxi", "GREEN", "local_taxi", parent = Category.TRANSPORT)
        val old = phone()
        listOf(pets, fun_, taxi).forEach(old::saveCategory)
        old.setBudget(taxi.category, 50_00)
        val backup = BackupContent.fromBytes(BackupContent(1, senders, old.export()).toBytes())

        val used = phone()
        used.saveCategory(pets.copy(name = "Dogs"))
        used.import(backup.tables)
        assertEquals(setOf(pets.copy(name = "Dogs"), fun_, taxi), used.categories().toSet())
        assertEquals(mapOf(taxi.category to 50_00L), used.budgets().byCategory)
    }

    @Test
    fun opensABackupFromVersion09() {
        val old = phone()
        old.save(listOf(BankMessage(Bank.CBE, "CBE", payment, 1)))
        val json = org.json.JSONObject().put("createdAt", 5).put("senders", org.json.JSONObject())
            .put("messages", old.export().getJSONArray("message"))
        val new = phone()
        assertEquals(1, new.import(BackupContent.fromBytes(json.toString().toByteArray()).tables))
    }

    @Test
    fun aDamagedRowRestoresNothing() {
        val old = phone()
        old.save(listOf(BankMessage(Bank.CBE, "CBE", payment, 2)))
        val messages = old.export()
        messages.getJSONArray("message").put(org.json.JSONObject().put("bank", "CBE"))
        val new = phone()
        assertFailsWith<Exception> { new.import(messages) }
        assertEquals(0, new.load(senders).size)
    }

    @Test
    fun opensOnlyWithTheRightPassword() {
        val content = "Sara Secretname".toByteArray()
        val file = BackupFile.lock(content, password)
        assertFalse("Secretname" in String(file, Charsets.ISO_8859_1))
        assertContentEquals(content, BackupFile.unlock(file, "$password "))
        assertFailsWith<WrongPasswordException> { BackupFile.unlock(file, "ሰላም horse café batterz") }
    }

    @Test
    fun refusesChangedOrForeignFiles() {
        val file = BackupFile.lock(ByteArray(50), password)
        // The last byte of the content, and one of the salt.
        listOf(file.size - 1, 20).forEach { at ->
            val changed = file.copyOf().also { it[at] = (it[at] + 1).toByte() }
            assertFailsWith<WrongPasswordException> { BackupFile.unlock(changed, password) }
        }
        val newer = file.copyOf().also { it[14] = 2 }
        assertEquals(true, assertFailsWith<BackupException> { BackupFile.check(newer) }.message?.contains("newer"))
        listOf(ByteArray(0), ByteArray(500), file.copyOf(30)).forEach {
            assertFailsWith<BackupException> { BackupFile.check(it) }
        }
    }

    @Test
    fun keepsSenderChoicesMadeOnThisPhone() {
        val merged = BackupContent.mergeSenders(
            current = mapOf(Bank.CBE to setOf("CBE"), Bank.BOA to emptySet()),
            backup = mapOf(Bank.CBE to setOf("cbe"), Bank.BOA to setOf("BOA"), Bank.ZEMEN to setOf("Zemen Bank", "CBE")),
        )
        assertEquals(
            mapOf(Bank.CBE to setOf("CBE"), Bank.BOA to setOf("BOA"), Bank.ZEMEN to setOf("Zemen Bank")),
            merged,
        )
    }
}
