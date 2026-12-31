package app.budget.parser

import app.budget.parser.Direction.IN
import app.budget.parser.Direction.OUT

/** Formats seen in real messages that Totals does not have. */
private val newerPatterns = listOf(
    MessagePattern(
        Bank.CBE, OUT, "CBE Account Transfer",
        """transferred\s+ETB\s*(?<amount>[\d,.]+)\s+from\s+account\s+(?<account>[\d*]+)\s+to\s+account\s+[\d*]+\s+\((?<receiver>.+?)\)\s*\..*?total\s+of\s+ETB\s*(?<totalAmount>[\d,.]+).*?balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.CBE, OUT, "CBE Transfer Debit with Name",
        """transfered\s+ETB\s*(?<amount>[\d,.]+)\s+to\s+(?<receiver>[^.]+?)\s+on\s+\d[^.]*?from\s+your\s+account\s+(?<account>[\d*]+).*?Balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.CBE, OUT, "CBE Other Bank Transfer",
        """transferred\s+ETB\s*(?<amount>[\d,.]+)\s+from\s+account\s+(?<account>[\d*]+)\s+to\s+an?\s+(?<receiver>.+?\s+bank)\s+account.*?total\s+of\s+ETB\s*(?<totalAmount>[\d,.]+).*?balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.CBE, IN, "CBE Account Received",
        """received\s+ETB\s*(?<amount>[\d,.]+)\s+from\s+account\s+[\d*]+\s+\((?<source>.+?)\)\s+to\s+your\s+account\s+(?<account>[\d*]+).*?balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.CBE, OUT, "CBE Debit Transaction",
        """debit\s+transaction\s+of\s+ETB\s*(?<amount>[\d,.]+).*?on\s+your\s+account\s+(?<account>[\d*]+).*?total\s+of\s+ETB\s*(?<totalAmount>[\d,.]+).*?balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.AWASH, OUT, "Awash Transfer with Charge",
        """sent\s+ETB\s*(?<amount>[\d,.]+)\s+To\s+(?<receiver>\S+)\s+by\s+Transaction\s+ID:\s*(?<reference>[A-Z0-9]+)\s+charge-\s*(?<serviceCharge>[\d,.]+)\s+VAT-\s*(?<vat>[\d,.]+).*?Available\s+Balance\s+is\s*(?:ETB\s*)?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.BOA, IN, "BOA Credit from Wallet",
        """account\s+(?<account>[\d*]+)\s+was\s+credited\s+with\s+ETB\s*(?<amount>[\d,.]+)\s+from\s+(?<source>.+?)\s+by\s+Reference\s+(?<reference>[A-Z0-9]+).*?Balance:\s*ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.ZEMEN, IN, "Zemen Withdrawal Reversed",
        """Birr\s*(?<amount>[\d,.]+)\s+(?<source>[^.]+?)(?:\s+(?:which|that))?\s+was\s+made\s+from\s+A/c\s+No\.?\s*(?<account>[\dx*]+)\s+on\s+\S+\s+has\s+been\s+reversed.*?Available\s+Bal\.?\s*is\s+Birr\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.ZEMEN, OUT, "Zemen Payment",
        """paid\s+ETB\s*(?<amount>[\d,.]+)\s+to\s+(?<receiver>.+?)\s+for\s+.+?\s+from\s+A/c\s+No\.?\s*(?<account>[\dx*]+)\s+with\s+reference\s+(?<reference>[A-Z0-9]+).*?Balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, OUT, "Telebirr Agent Withdrawal",
        """telebirr\s+account\s+\S+\s+has\s+been\s+debited\s+with\s+ETB\s*(?<amount>[\d,.]+)\s+on\s+.+?\s+at\s+(?<receiver>telebirr\s+Agent\s+\w+).*?transaction\s+number\s+is\s*(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, IN, "Telebirr Reversal",
        """transaction\s+\S+\s+is\s+reversed\s+by\s+(?<reference>[A-Z0-9]+)\s+and\s+your\s+account\s+is\s+credited\s+with\s+ETB\s*(?<amount>[\d,.]+).*?balance\s+is\s+ETB\s*(?<balance>[\d,.]+)""",
    ),
)

/** Broad formats, tried only when nothing more specific matches. */
private val fallbackPatterns = listOf(
    MessagePattern(
        Bank.ZEMEN, OUT, "Zemen Made From Account",
        """Birr\s*(?<amount>[\d,.]+)\s+(?<service>[^.]+?)\s+has\s+been\s+made\s+from\s+A/c\s+No\.?\s*(?<account>[\dx*]+)(?:\s+to\s+A/c\s+(?:of|No\.?)\s*(?<receiver>[\dx*]+))?.*?Available\s+Bal\.?\s*is\s+Birr\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.ZEMEN, IN, "Zemen Made To Account",
        """Birr\s*(?<amount>[\d,.]+)\s+(?<source>[^.]+?)\s+has\s+been\s+made\s+to\s+A/c\s+No\.?\s*(?<account>[\dx*]+).*?Available\s+Bal\.?\s*is\s+Birr\s*(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, OUT, "Telebirr Other Payment",
        """paid\s+(?:one-time\s+fee\s+of\s+)?ETB\s*(?<amount>[\d,.]+)\s+(?:to|for)\s+(?<receiver>.+?)(?:\s+with\s+payment\s+(?:\w+\s+)?number\s+\S+)?\s+on\s+\d.*?transaction\s+number\s+is\s*(?<reference>[A-Z0-9]+).*?balance\s+is\s+(?:ETB\s*)+(?<balance>[\d,.]+)""",
    ),
)

/** Order matters: the first pattern that matches wins. */
internal val messagePatterns: List<MessagePattern> = newerPatterns + totalsPatterns + fallbackPatterns
