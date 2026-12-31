package app.budget.parser

object Redactor {
    /** Hides numbers, reference codes and link contents. Names are kept, so check before sharing. */
    fun hideNumbers(message: String): String =
        WORD.replace(hideLinks(message)) { word ->
            val hasDigit = word.value.any(Char::isDigit)
            word.value.map { char ->
                when {
                    char.isDigit() -> '0'
                    hasDigit && char.isLetter() && !word.value.startsWith("ETB") -> 'X'
                    else -> char
                }
            }.joinToString("")
        }

    /**
     * Keeps only common banking words, so names, shops and places become "_" without having to
     * recognise them. Messages with the same layout give the same text and can be counted.
     */
    fun outline(message: String): String {
        val words = WORD.replace(hideLinks(message)) { match ->
            val word = match.value
            when {
                word.any(Char::isDigit) -> {
                    val currency = word.takeWhile(Char::isLetter)
                    if (currency.lowercase() in setOf("etb", "birr")) "${currency}0" else "0"
                }
                word.lowercase() in COMMON_WORDS -> word
                else -> "_"
            }
        }
        return words.replace(NUMBER, "0").replace(BLANKS, "_").replace(SPACES, " ").trim()
    }

    private fun hideLinks(message: String): String =
        LINK.replace(message) { "${it.groupValues[1]}/…" }

    private val LINK = Regex("""(https?://[^/\s?#]+)[^\s]*""", RegexOption.IGNORE_CASE)
    private val WORD = Regex("""[\p{L}\p{N}]+""")
    private val NUMBER = Regex("""0(?:[*,.:/-]*0)+""")
    private val BLANKS = Regex("""_(?:[\s&.,'/-]*_)+""")
    private val SPACES = Regex("""\s+""")

    private val COMMON_WORDS: Set<String> = """
        a about account accounts acct active additional agent airtime all am amount an and any app applied apps
        approved are as at atm available awash bal balance bank banking been bill birr branch buy by call
        cancelled card cash cashback cbe center charge charged charges code com commercial commission completed
        contact credit credited currency current customer daily dashen date day dear debit debited declined deposit
        deposited did digital disaster discount do done due e enjoy etb ethiopia ethio telecom expire expired expires
        failed fee fees feedback for free from fund fuel gift goods has have help hello https http i id if in including
        incoming info initiated insufficient interest internet inward is it item last ledger limit link loan
        made make maintenance merchant message mobile money monthly more my name net new no not note now number of on
        one online only open or order other otp our out outgoing outward overdraft own package paid password
        pay payment payments penalty phone pin please point pos principal purchase purchased purpose
        reason receipt received receiver recharge recharged recovery ref reference refund refunded rejected
        remaining remark repaid repayment request requested response reversal reversed risk rtgs s salary sale
        savings secure security send sender sent service share sms source statement status stamp success successful
        successfully sum tax telebirr teller thank thanks that the this through time tip to today total transaction
        transactions transfer transfered transferred transferring type until use used using ussd valid
        value vat via view visit wallet was wallets we website will with withdraw withdrawal withdrawn within you
        your yourtelebirr abyssinia apollo zemen ib miscellaneous location download click
    """.split(Regex("""\s+""")).filter { it.isNotEmpty() }.toSet()
}
