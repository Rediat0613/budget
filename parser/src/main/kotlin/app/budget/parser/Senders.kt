package app.budget.parser

object Senders {
    /**
     * Compares the whole sender. A partial match would treat a text from +251912712345 as
     * Telebirr, whose sender is "127". Case, spaces and punctuation are ignored, because one bank
     * can send as both "Zemen Bank" and "ZEMENBANK".
     */
    fun matches(a: String, b: String): Boolean = key(a) == key(b)

    /** The same for every spelling of one sender. */
    fun key(sender: String): String =
        sender.filter(Char::isLetterOrDigit).lowercase().ifEmpty { sender.trim() }

    fun bankFor(sender: String, assignments: Map<Bank, Set<String>>): Bank? =
        assignments.entries.firstOrNull { (_, senders) -> senders.any { matches(it, sender) } }?.key

    fun suggest(sendersInInbox: Collection<String>): Map<Bank, Set<String>> =
        Bank.entries.associateWith { bank ->
            sendersInInbox.filter { found -> bank.knownSenders.any { matches(it, found) } }.toSet()
        }.filterValues { it.isNotEmpty() }

    /**
     * Fills in banks that have no entry yet. An entry with no senders means the user chose none,
     * so it is left alone, and a sender already given to one bank is never given to another.
     */
    fun withSuggestions(
        assignments: Map<Bank, Set<String>>,
        sendersInInbox: Collection<String>,
    ): Map<Bank, Set<String>> {
        val unassigned = sendersInInbox.filter { bankFor(it, assignments) == null }
        return suggest(unassigned).filterKeys { it !in assignments } + assignments
    }

    /** Unused senders whose name resembles the bank's, since banks often use more than one. */
    fun similar(bank: Bank, assignments: Map<Bank, Set<String>>, sendersInInbox: Collection<String>): List<String> =
        sendersInInbox.filter { name ->
            bankFor(name, assignments) == null && bank.keywords.any { name.contains(it, ignoreCase = true) }
        }

    /** Banks send from names or short codes, so ordinary phone numbers are left out of the picker. */
    fun looksLikePerson(sender: String): Boolean {
        val compact = sender.filterNot { it == ' ' || it == '-' || it == '(' || it == ')' }
        val digits = compact.removePrefix("+")
        return digits.isNotEmpty() && digits.all(Char::isDigit) && digits.length >= 7
    }
}
