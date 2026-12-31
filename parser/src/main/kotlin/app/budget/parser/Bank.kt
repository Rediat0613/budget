package app.budget.parser

/**
 * [knownSenders] are used to suggest a match on first run, spelled as the phone shows them.
 * [keywords] help find other senders that may belong to the same bank.
 */
enum class Bank(val displayName: String, val knownSenders: List<String>, val keywords: List<String>) {
    CBE("Commercial Bank of Ethiopia", listOf("CBE"), listOf("cbe", "commercial")),
    TELEBIRR("Telebirr", listOf("127"), listOf("telebirr", "tele birr")),
    /** Includes Apollo, which is part of Bank of Abyssinia. */
    BOA("Bank of Abyssinia", listOf("BOA"), listOf("boa", "abyssinia", "apollo")),
    ZEMEN("Zemen Bank", listOf("Zemen Bank"), listOf("zemen")),
    DASHEN("Dashen Bank", listOf("DashenBank"), listOf("dashen", "amole")),
    AWASH("Awash Bank", listOf("Awash Bank"), listOf("awash")),
}
