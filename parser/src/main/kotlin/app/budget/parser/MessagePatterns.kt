package app.budget.parser

/*
 * Message formats from Totals (https://github.com/detached-space/totals, commit c098cb9),
 * file app/assets/sms_patterns.json. Copyright (c) 2025 - present, Detached. MIT License;
 * the full notice is in THIRD_PARTY_NOTICES.md.
 *
 * Changes from the original: only the banks this app supports, "Awash debit with no ref" reads
 * its direction from the message, "Telebirr Received from Bank" captures the bank's name, and
 * "Telebirr Transaction Reversal" is left out because it carries no amount. The Telebirr merchant
 * patterns no longer cut shop names at words starting with "on". "Zemen Account Debit" keeps the
 * cents of the balance. "CBE ATM withdrawal" matched any debit without a receipt link, so it now
 * needs the word ATM, and the rest go to "CBE credit or debit, no ref". Three patterns that an earlier one always matched first are removed.
 *
 * Order matters: the first pattern that matches wins.
 */
internal class MessagePattern(
    val bank: Bank,
    val direction: Direction,
    val name: String,
    expression: String,
) {
    val regex = Regex(expression, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    val groups: Set<String> = GROUP_NAME.findAll(expression).map { it.groupValues[1] }.toSet()

    private companion object {
        val GROUP_NAME = Regex("""\(\?<([A-Za-z][A-Za-z0-9]*)>""")
    }
}

internal val totalsPatterns: List<MessagePattern> = listOf(
    MessagePattern(
        Bank.CBE, Direction.IN, "CBE Payroll Credit",
        """Account\s+(?<account>\d\*+\d+)\s+has been credited.*?ETB\s+(?<amount>[\d,.]+).*?Balance is ETB\s+(?<balance>[\d,.]+).*?/(?:BranchReceipt|Receipt)/(?<reference>[A-Z0-9]+)""",
    ),
    MessagePattern(
        Bank.CBE, Direction.IN, "CBE Credit with Account",
        """(?:Account|Acct)\s+(?<account>[\d\*]+).*?credited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Debit with Account and Service Charge",
        """(?:Account|Acct)\s+(?<account>[\d\*]+).*?debited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?(?:\.?Service charge|\.?S\.charge|\.?service charge|\.?s\.charge)\s+of\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+VAT\(15%\)\s+of\s+ETB\s*(?<vat>[\d,.]+)\s+with\s+(?:a\s+)?total\s+of\s+ETB\s*(?<totalAmount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Debit with Account and Service Charge (with a S.charge format)",
        """(?:Account|Acct)\s+(?<account>[\d\*]+).*?debited\s+with\s+a\s+(?:\.?Service charge|\.?S\.charge|\.?service charge|\.?s\.charge)\s+of\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+15%\s+VAT\s+of\s+ETB\s*(?<vat>[\d,.]+)[,\s]+with\s+a\s+total\s+of\s+ETB\s*(?<totalAmount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Debit with Account and Service Charge (including format, no of)",
        """(?:Account|Acct)\s+(?<account>[\d\*]+).*?debited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?including\s+(?:\.?Service charge|\.?S\.charge|\.?service charge|\.?s\.charge)\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+VAT\(15%\)\s*(?:ETB\s*(?<vat>[\d,.]+)|.).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Debit with Account and Service Charge (Including format)",
        """(?:Account|Acct)\s+(?<account>[\d\*]+).*?debited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?Including\s+(?:\.?Service charge|\.?S\.charge|\.?service charge|\.?s\.charge)\s+and\s+VAT\(15%\)\s+with\s+(?:a\s+)?total\s+of\s+ETB\s*(?<totalAmount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Debit with Account",
        """(?:Account|Acct)\s+(?<account>[\d\*]+).*?debited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.IN, "CBE Credit Basic",
        """credited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Debit Basic with Service Charge",
        """debited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?(?:\.?Service charge|\.?S\.charge|\.?service charge|\.?s\.charge)\s+of\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+VAT\(15%\)\s+of\s+ETB\s*(?<vat>[\d,.]+)\s+with\s+(?:a\s+)?total\s+of\s+ETB\s*(?<totalAmount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Debit Basic",
        """debited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE Transfer Debit",
        """transfered\s+ETB\s?(?<amount>[\d,.]+)\s+to.*?from\s+your\s+account\s+(?<account>[\d\*]+).*?Balance\s+is\s+ETB\s?(?<balance>[\d,.]+).*?((id=|BranchReceipt/)(?<reference>FT\w+))""",
    ),
    MessagePattern(
        Bank.CBE, Direction.OUT, "CBE ATM withdrawal",
        """(?=.*\bATM\b)Account\s+(?<account>\d\*+\d+).*?debited\s+with\s+ETB\s+(?<amount>[\d,.]+).*?Balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.CBE, Direction.IN, "CBE credit or debit, no ref",
        """Account\s+(?<account>\d\*+\d+).*?(?<type>credited|debited)\s+with\s+ETB\s+(?<amount>[\d,.]+).*?Balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Account Debit",
        """account\s+(?<account>[\d\*x]+)\s+has\s+been\s+debited\s+with\s+ETB\s+(?<amount>[\d,.]+).*?Your\s+current\s+balance\s+is\s+ETB\s+(?<balance>[\d,.]+).*?https?:\/\/[^\s]+\/(?<reference>[A-Z0-9-]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Account Debit (Transfer)",
        """sent\s+ETB\s+(?<amount>[\d,.]+)\s+To\s+\((?<receiver>[\d\*x]+)\).*?Transaction\s+ID:\s+(?<reference>[A-Z0-9]+).*?Available\s+Balance\s+is\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Account Debit no ref",
        """Account\s+(?<account>[\d\*x]+)\s+has\s+been\s+debited\s+with\s+ETB-(?<amount>[\d,.]+).*?applied\s+on\s+(?<date>[\d\s:-]+).*?Current\s+balance:\s+ETB(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.IN, "Awash Account Credit (TeleBirr C2B)",
        """Account\s+(?<account>[\d\*x]+)\s+has\s+been\s+Credited\s+with\s+ETB\s+(?<amount>[\d,.]+).*?to\s+Awash\s+with\s+reference\s+(?<reference>[A-Z0-9]+).*?balance\s+now\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Other Bank Transfer",
        """You\s+have\s+transferred\s+to\s+other\s+bank\s+ETB\s+(?<amount>[\d,.]+)\s+To\s+(?<receiver>[^\(]+).*?Your\s+available\s+Balance\s+is\s+ETB\s+(?<balance>[\d,.]+).*?Receipt\s+Link:\s*https?:\/\/[^\s]+\/(?<reference>[A-Z0-9-]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Telebirr Transfer",
        """Telebirr\s+Transfer\s+of\s+(?<amount>[\d,.]+)\s+ETB\s+to\s+(?<receiver>[^-]+)\s+-\s+(?<receiverAccount>[\d]+).*?Your\s+Balance\s+is\s+ETB\s+(?<balance>[\d,.]+).*?Receipt\s+Link:\s*https?:\/\/[^\s]+\/(?<reference>[A-Z0-9-]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.IN, "Awash Account Credit",
        """Account\s+(?<account>[\d\*x]+)\s+has\s+been\s+Credited\s+with\s+ETB\s+(?<amount>[\d,.]+).*?Your\s+balance\s+now\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Airtime Purchase",
        """bought\s+airtime\s+worth\s+ETB\s+(?<amount>[\d,.]+)\s+for\s+(?<receiver>[\d+]+).*?Balance\s+is\s+ETB\s+(?<balance>[\d,.]+).*?Receipt\s+Link:.*?-(?<reference>[A-Z0-9-]+)\.""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Merchant Payment",
        """Merchant\s+payment\s+of\s+(?<amount>[\d,.]+)\s+ETB\s+to\s+(?<receiver>[^.]+)\.\s+Ref\s+(?<reference>[\dA-Z]+).*?Receipt\s+Link:\s*https?:\/\/[^\s]+""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash debit with no ref",
        """Account\s+(?<account>[0-9xX*]+).*?(?<type>Debited|Credited)\s+with\s+ETB\s+-?(?<amount>[\d,.]+).*?balance\s+now\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.AWASH, Direction.OUT, "Awash Other Bank Transfer (Flexible)",
        """You\s+have\s+transferred\s+to\s+.*?\s+Amount\s+(?<amount>[\d,.]+)\s*ETB\s+To\s+(?<receiverAccount>\d+)\s+\((?<receiver>[^)]+)\).*?Balance\s+is\s+ETB\s+(?<balance>[\d,.]+).*?Receipt\s+Link:\s*https?:\/\/[^\s]+\/(?<reference>[A-Z0-9-]+)""",
    ),
    MessagePattern(
        Bank.BOA, Direction.OUT, "BOA Debit",
        """account\s+(?<account>[\d\*]+)\s+was\s+debited\s+with\s+ETB\s+(?<amount>[\d,.]+)\s*\.\s*Available\s+Balance:\s*ETB\s+(?<balance>[\d,.]+)\s*\.\s*Receipt:\s*https?:\/\/[^\s]+\?trx=(?<reference>FT[A-Z0-9]+)""",
    ),
    MessagePattern(
        Bank.BOA, Direction.IN, "BOA Credit",
        """account\s+(?<account>[\d\*]+).*?credited\s+with\s+ETB\s+(?<amount>[\d,.]+)\s+by\s+(?<source>[^.]+)\.\s+Available\s+Balance:\s+ETB\s+(?<balance>[\d,.]+).*?Receipt:\s*https?:\/\/[^\s]+\?trx=(?<reference>FT[A-Z0-9]+)""",
    ),
    MessagePattern(
        Bank.BOA, Direction.IN, "BOA Transfer Credit (old)",
        """account\s+(?<account>[\d\*]+).*?credited\s+with\s+ETB\s+(?<amount>[\d,\.]+).*?transfer\s+made\s+by\s+(?<source>.+?)\s+through.*?available\s+balance.*?ETB\s+(?<balance>[\d,\.]+)""",
    ),
    MessagePattern(
        Bank.BOA, Direction.OUT, "BOA Transfer Debit (old)",
        """account\s+(?<account>[\d\*]+).*?debited\s+with\s+ETB\s+(?<amount>[\d,\.]+).*?account transfer you made\s+through\s+(?<source>.+?)\..*?available\s+balance.*?ETB\s+(?<balance>[\d,\.]+)""",
    ),
    MessagePattern(
        Bank.BOA, Direction.IN, "BOA Transfer Credit (no ref)",
        """account\s+(?<account>[\d\*]+).*?credited\s+with\s+ETB\s+(?<amount>[\d,\.]+).*?transfer\s+made\s+by\s*(?<source>.*?)\s+through.*?available\s+balance.*?ETB\s+(?<balance>[\d,\.]+)""",
    ),
    MessagePattern(
        Bank.DASHEN, Direction.IN, "Dashen Telebirr Credit",
        """received\s+ETB\s+(?<amount>[\d,.]+).*?Ref\s+No:?\s*(?<reference>\d+).*?on\s+(?<date>\d{2}\/\d{2}\/\d{4})\s+\d{2}:\d{2}:\d{2}.*?account\s+'(?<account>[\d\*]+)'.*?balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.DASHEN, Direction.OUT, "Dashen Telebirr Transfer Debit (with Receipt Ref)",
        """ETB\s+(?<amount>[\d,.]+)\s+has\s+been\s+debited\s+from\s+your\s+account\s+(?<account>[\d\*]+).*?on\s+(?<date>\d{4}-\d{2}-\d{2})\s+at\s+\d{2}:\d{2}:\d{2}.*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,.]+).*?receipt\/+(?<reference>[A-Z0-9]+)""",
    ),
    MessagePattern(
        Bank.DASHEN, Direction.IN, "Dashen Account Credit",
        """account\s+'(?<account>[\d\*]+)'.*?credited\s+with\s+ETB\s+(?<amount>[\d,.]+).*?on\s+(?<date>\d{2}\/\d{2}\/\d{4}).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.DASHEN, Direction.IN, "Dashen Account Transfer Credit",
        """transferred\s+ETB\s+(?<amount>[\d,.]+)\s+to\s+your\s+account\s+'(?<account>[\d\*]+)'.*?on\s+(?<date>\d{2}\/\d{2}\/\d{4}).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.DASHEN, Direction.OUT, "Dashen Account Debit",
        """account\s+'(?<account>[\d\*]+)'\s+is\s+debited\s+with\s+ETB\s+(?<amount>[\d,.]+)\s+on\s+(?<date>\d{2}\/\d{2}\/\d{4}).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.DASHEN, Direction.OUT, "Dashen Account Debit 2",
        """account\s+(?<account>[\d\*]+)\s+has\s+been\s+debited\s+with\s+ETB\s+(?<amount>[\d,.]+).*?on\s+(?<date>\d{4}-\d{2}-\d{2}).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.ZEMEN, Direction.IN, "Zemen Account Credit",
        """account\s+(?<account>[\dx]+)\s+has\s+been\s+credited\s+with\s+ETB\s+(?<amount>[\d,.]+).*?with\s+reference\s+(?<reference>[A-Z0-9]+)\s+on\s+(?<date>\d{1,2}-[A-Za-z]{3}-\d{4}).*?Current\s+Balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.ZEMEN, Direction.OUT, "Zemen ATM Withdrawal",
        """Birr\s+(?<amount>[0-9,.]+)\s+ATM.*?No\.\s+(?<account>[0-9xX*]+).*?on\s+(?<date>[0-9]{1,2}-[a-zA-Z]{3}-[0-9]{4}).*?Bal\.\s+is\s+Birr\s+(?<balance>[0-9,.]+).*?rt/(?<reference>[A-Z0-9]+)""",
    ),
    MessagePattern(
        Bank.ZEMEN, Direction.OUT, "Zemen ATM Withdrawal",
        """Birr\s+(?<amount>[\d,]+(?:\.\d+)?)\s+ATM\s+cash\s+withdrawal\s+has\s+been\s+made\s+from\s+A/c\s+No\.\s+(?<account>[\dx]+)\s+on\s+(?<date>\d{1,2}-[A-Za-z]{3}-\d{4}).*?Available\s+Bal\.\s+is\s+Birr\s+(?<balance>[\d,]+(?:\.\d+)?).*?(?:https?://share\.zemenbank\.com/rt/(?<reference>[A-Za-z0-9]+)/pdf)?""",
    ),
    MessagePattern(
        Bank.ZEMEN, Direction.OUT, "Zemen Account Debit",
        """account\s+(?<account>[0-9xX*]+).*?debited\s+with\s+(?:ETB|Birr)\s+(?<amount>[0-9,.]+).*?on\s+(?<date>[0-9]{1,2}-[a-zA-Z]{3}-[0-9]{4}).*?Balance\s+is\s+(?:ETB|Birr)\s*(?<balance>[0-9][0-9,.]*).*?ft\/(?<reference>[A-Z0-9]+)""",
    ),
    MessagePattern(
        Bank.ZEMEN, Direction.OUT, "Zemen to Telebirr",
        """account\s+(?<account>[0-9xX*]+).*?debited\s+with\s+ETB\s*(?<amount>[0-9.,]*).*?on\s+(?<date>[0-9]{1,2}-[a-zA-Z]{3}-[0-9]{4}).*?Balance\s+is\s+ETB\s*(?<balance>[0-9.,]*).*?(?:ft\/(?<reference>[^/\s]+))?""",
    ),
    MessagePattern(
        Bank.ZEMEN, Direction.IN, "Zemen Account Credit From Other Bank",
        """account\s+(?<account>[0-9xX*]+).*?credited\s+with\s+ETB\s*(?<amount>[0-9.,]*).*?on\s+(?<date>[0-9]{1,2}-[a-zA-Z]{3}-[0-9]{4}).*?Balance\s+is\s+ETB\s*(?<balance>[0-9.,]*)""",
    ),
    MessagePattern(
        Bank.ZEMEN, Direction.IN, "Zemen Inward RTGS Transfer",
        """Birr\s+(?<amount>[\d,]+(?:\.\d+)?)\s+Inward\s+RTGS\s+transfer.*?to\s+A\/c\s+No\.\s+(?<account>[\dx]+)\s+on\s+(?<date>\d{1,2}-[A-Za-z]{3}-\d{4}).*?Available\s+Bal\.\s+is\s+Birr\s+(?<balance>[\d,]+\.\d{2})""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr P2P Transfer with Service Fee",
        """transferred\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+(?<receiver>[^(]+?)\s*\(.*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?(?:The|the)\s+service\s+fee\s+is\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+15%\s+VAT\s+on\s+the\s+service\s+fee\s+is\s+ETB\s*(?<vat>[\d,.]+).*?(?:balance|E-Money Account\s+balance)\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr P2P Transfer with Service Fee (combined)",
        """transferred\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+(?<receiver>[^(]+?)\s*\(.*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?(?:The|the)\s+service\s+fee\s*\(including\s+15%\s+VAT\)\s+is\s+ETB\s*(?<totalFees>[\d,.]+).*?(?:balance|E-Money Account\s+balance)\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr P2P Transfer with Service Fee (fee only)",
        """transferred\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+(?<receiver>[^(]+?)\s*\(.*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?(?:The|the)\s+service\s+fee\s+is\s+ETB\s*(?<serviceCharge>[\d,.]+)\.\s*(?:Your|your).*?(?:balance|E-Money Account\s+balance)\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr P2P Transfer",
        """transferred\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+(?<receiver>[^(]+?)\s*\(.*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Transfer to banks with Service Fee",
        """transferred\s+ETB\s+(?<amount>[\d,]+(?:\.\d+)?)\s+successfully\s+from\s+yourtelebirr\s+account\s+(?<account>\d+).*?on\s+(?<date>\d{1,2}/\d{1,2}/\d{4}).*?telebirr\s+transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?(?:The|the)\s+service\s+fee\s*(\(including\s+15%\s+VAT\)\s+is\s+ETB\s*(?<totalFees>[\d,.]+)|is\s+ETB\s*(?<serviceCharge>[\d,.]+)(?:\s+and\s+15%\s+VAT\s+on\s+the\s+service\s+fee\s+is\s+ETB\s*(?<vat>[\d,.]+))?).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,]+\.\d{2})""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Transfer to banks",
        """transferred\s+ETB\s+(?<amount>[\d,]+(?:\.\d+)?)\s+successfully\s+from\s+yourtelebirr\s+account\s+(?<account>\d+).*?on\s+(?<date>\d{1,2}/\d{1,2}/\d{4}).*?telebirr\s+transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,]+\.\d{2})""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr to Bank Transfer with Service Fee",
        """transferred\s+ETB\s?(?<amount>[\d,.]+).*?from\s+your\s+telebirr\s+account\s+(?<account>\d+)\s+to\s+(?<receiver>.+?)\s+account\s+number\s+(?<bankAccount>\d+).*?telebirr\s+transaction\s+number\s*is\s*(?<reference>[A-Z0-9]+).*?(?:The|the)\s+service\s+fee\s+is\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+15%\s+VAT\s+on\s+the\s+service\s+fee\s+is\s+ETB\s*(?<vat>[\d,.]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr to Bank Transfer",
        """transferred\s+ETB\s?(?<amount>[\d,.]+).*?from\s+your\s+telebirr\s+account\s+(?<account>\d+)\s+to\s+(?<receiver>.+?)\s+account\s+number\s+(?<bankAccount>\d+).*?telebirr\s+transaction\s+number\s*is\s*(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Merchant Purchase with Service Fee",
        """paid\s+ETB\s?(?<amount>[\d,.]+)\s+for\s+goods\s+purchased\s+from\s+(?<receiver>.+?)\s+on\b.*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?(?:The|the)\s+service\s+fee\s+is\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+15%\s+VAT\s+on\s+the\s+service\s+fee\s+is\s+ETB\s*(?<vat>[\d,.]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Bill Payment with Service Fee",
        """paid\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+(?<receiver>.+?)\s+with\s+Payment\s+number.*?on.*?(?:The|the)\s+service\s+fee\s+is\s+ETB\s*(?<serviceCharge>[\d,.]+)\s+and\s+15%\s+VAT\s+on\s+the\s+service\s+fee\s+is\s+ETB\s*(?<vat>[\d,.]+).*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Merchant Purchase",
        """paid\s+ETB\s?(?<amount>[\d,.]+)\s+for\s+goods\s+purchased\s+from\s+(?<receiver>.+?)\s+on\b.*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Bill Payment",
        """paid\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+(?<receiver>.+?)\s*(?:;|,\s*Bill).*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.IN, "Telebirr Money Received (P2P)",
        """received\s+ETB\s?(?<amount>[\d,.]+).*?\s+from\s+(?<sender>.+?)\s+on\s+(?<date>\d{1,2}[\/]\d{1,2}[\/]\d{4}\s+\d{1,2}:\d{2}:\d{2}).*?transaction\s+number\s+is\s*(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.IN, "Telebirr Received from Bank",
        """received\s+ETB\s?(?<amount>[\d,.]+)\s+by\s+transaction\s+number\s*(?<reference>[A-Z0-9]+).*?from\s+(?<source>.*?)\s+to\s+your\s+telebirr\s+account.*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr ATM Withdrawal with Service Fee (combined)",
        """request\s+to\s+withdraw\s+ETB\s?(?<amount>[\d,.]+).*?from\s+your\s+telebirr\s+account\s+(?<account>\d+).*?(?:The|the)\s+service\s+fee\s*\(including\s+15%\s+VAT\)\s+is\s+ETB\s*(?<totalFees>[\d,.]+).*?(?:transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?)?(?:current\s+)?(?:Account\s+)?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr ATM Withdrawal with Service Fee (fee only)",
        """request\s+to\s+withdraw\s+ETB\s?(?<amount>[\d,.]+).*?from\s+your\s+telebirr\s+account\s+(?<account>\d+).*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?(?:The|the)\s+service\s+fee\s+is\s+ETB\s*(?<serviceCharge>[\d,.]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr debit for package",
        """paid\s+ETB\s+(?<amount>[\d,]+(?:\.\d{2})?)\s+for\s+(?<receiver>.+?)\s+purchase\s+made.*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,]+(?:\.\d{2})?)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.IN, "Telebirr Received from Awash",
        """received\s+ETB\s+(?<amount>[\d,.]+)\s+by\s+transaction\s+number\s+(?<reference>[A-Z0-9]+).*?current\s+balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Transfer with Receiver and typo",
        """transferred\s+ETB\s+(?<amount>[\d,.]+)\s+to\s+(?<receiver>.*?)\s+on\s+.*?transaction\s+number\s+is\s*(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s+(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Airtime Recharge",
        """recharged\s+ETB\s?(?<amount>[\d,.]+)\s+airtime\s+for\s+(?<phone>\d+).*?on\s+(?<date>\d{1,2}/\d{1,2}/\d{4}\s+\d{1,2}:\d{2}:\d{2}).*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.IN, "Telebirr Account Credit (No Reference)",
        """account\s+has\s+been\s+credited\s+with\s+ETB\s?(?<amount>[\d,.]+).*?current\s+telebirr\s+E-Money\s+Account\s+balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Bill Payment with Payment Number",
        """paid\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+(?<merchant>[^\n]+?)\s+with\s+Payment\s+number\s+(?<paymentRef>[^\s]+).*?on\s+(?<date>\d{1,2}/\d{1,2}/\d{4}\s+\d{1,2}:\d{2}:\d{2}).*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Service Payment",
        """paid\s+ETB\s?(?<amount>[\d,.]+)\s+for\s+(?<service>[^\n]+?)\s+on\s+(?<date>\d{1,2}/\d{1,2}/\d{4}\s+\d{1,2}:\d{2}:\d{2}).*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
    MessagePattern(
        Bank.TELEBIRR, Direction.OUT, "Telebirr Bill Payment",
        """paid\s+ETB\s?(?<amount>[\d,.]+)\s+to\s+pay\s+bill\s+for\s+(?<billNumber>[^\s]+).*?on\s+(?<date>\d{1,2}/\d{1,2}/\d{4}\s+\d{1,2}:\d{2}:\d{2}).*?transaction\s+number\s+is\s+(?<reference>[A-Z0-9]+).*?balance\s+is\s+ETB\s?(?<balance>[\d,.]+)""",
    ),
)
