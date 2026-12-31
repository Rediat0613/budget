package app.budget.parser

import app.budget.parser.Bank.AWASH
import app.budget.parser.Bank.BOA
import app.budget.parser.Bank.CBE
import app.budget.parser.Bank.DASHEN
import app.budget.parser.Bank.TELEBIRR
import app.budget.parser.Bank.ZEMEN
import app.budget.parser.Direction.IN
import app.budget.parser.Direction.OUT

/** Invented messages, written to fit the known formats. Never paste a real message here. */
class Sample(
    val bank: Bank,
    val message: String,
    val direction: Direction,
    val total: String,
    val fees: String = "0",
    val balance: String?,
    val reference: String?,
    val account: String? = null,
    val counterparty: String? = null,
)

private const val CBE_LINK = "https://apps.cbe.com.et:100/?id=FT25001ABCDE12345678"
private const val CBE_REF = "FT25001ABCDE"

val samples = listOf(
    // CBE
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been credited with salary of ETB 10,000.00. Your Current Balance is ETB 12,500.50. https://apps.cbe.com.et/BranchReceipt/FT25001ABCDE", IN, "10,000.00", balance = "12,500.50", reference = CBE_REF, account = "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been Credited with ETB 500.00 from Kebede. Your Current Balance is ETB 1,500.00. Thank you for Banking with CBE! $CBE_LINK", IN, "500", balance = "1,500", reference = CBE_REF, account = "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 100.00. Service charge of ETB 0.50 and VAT(15%) of ETB 0.08 with a total of ETB 100.58. Your Current Balance is ETB 899.42. $CBE_LINK", OUT, "100.58", "0.58", "899.42", CBE_REF, "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with a S.charge of ETB 5.00 and 15% VAT of ETB 0.75, with a total of ETB 105.75. Your Current Balance is ETB 794.25. $CBE_LINK", OUT, "105.75", "5.75", "794.25", CBE_REF, "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 105.75 including Service charge ETB5.00 and VAT(15%) ETB0.75. Your Current Balance is ETB 794.25.", OUT, "105.75", "5.75", "794.25", null, "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 100.00 Including Service charge and VAT(15%) with a total of ETB 105.75. Your Current Balance is ETB 794.25. $CBE_LINK", OUT, "105.75", "5.75", "794.25", CBE_REF, "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 40.00. Your Current Balance is ETB 754.25. $CBE_LINK", OUT, "40", balance = "754.25", reference = CBE_REF, account = "1234"),
    Sample(CBE, "Dear Customer, you are credited with ETB 70.00. Your Current Balance is ETB 824.25. $CBE_LINK", IN, "70", balance = "824.25", reference = CBE_REF),
    Sample(CBE, "Dear Customer, you are debited with ETB 100.00. Service charge of ETB 1.00 and VAT(15%) of ETB 0.15 with total of ETB 101.15. Your Current Balance is ETB 723.10. $CBE_LINK", OUT, "101.15", "1.15", "723.10", CBE_REF),
    Sample(CBE, "Dear Customer, you are debited with ETB 23.10. Your Current Balance is ETB 700.00. $CBE_LINK", OUT, "23.10", balance = "700", reference = CBE_REF),
    Sample(CBE, "Dear Abebe, You have transfered ETB 200.00 to Kebede on 01/01/2026 from your account 1*****1234. Your Current Balance is ETB 500.00. $CBE_LINK", OUT, "200", balance = "500", reference = CBE_REF, account = "1234", counterparty = "Kebede"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 300.00 at ATM. Your Current Balance is ETB 200.00.", OUT, "300", balance = "200", reference = null, account = "1234"),
    Sample(CBE, "Dear Abebe, You have transfered ETB 20.00 to another account from your account 1*****1234. Your Current Balance is ETB 480.00. $CBE_LINK", OUT, "20", balance = "480", reference = CBE_REF, account = "1234"),
    // The charge for a payment, sent as its own message.
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with a S.charge of ETB 5.00 and 15% VAT of ETB 0.75, with a total of ETB 5.75. Your Current Balance is ETB 194.25. $CBE_LINK", OUT, "5.75", "5.75", "194.25", CBE_REF, "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with a S.charge of ETB 5.00 and 15% VAT of ETB 0.75, with a total of ETB 6.00 and Disaster Recovery(5%) of ETB 0.25. Your Current Balance is ETB 188.25. $CBE_LINK", OUT, "6", "6", "188.25", CBE_REF, "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 8.25. Your Current Balance is ETB 180.00.", OUT, "8.25", balance = "180", reference = null, account = "1234"),
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been credited with ETB 50.00. Your Current Balance is ETB 250.00.", IN, "50", balance = "250", reference = null, account = "1234"),
    Sample(CBE, "Dear Abebe Kebede You have successfully transferred ETB 1,000.00 from account 1**1234 to account 1**9876 (Sara Alemu/North Cafe (Main) &c). Service charge of ETB 5.00 and VAT(15%) of ETB 0.75 and Disaster Recovery(5%) of 0.25 with total of ETB 1,006.00. Your current balance is ETB 2,000.00. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/A1-abCDefGHij for feedback: https://forms.gle/abc123", OUT, "1,006", "6", "2,000", null, "1234", "Sara Alemu/North Cafe (Main) &c"),
    Sample(CBE, "Dear Abebe You have received ETB 300.00 from account 1**9876 (Sara Alemu) to your account 1**1234. Your current balance is ETB2,300.00. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/A1-abCDefGHij", IN, "300", balance = "2,300", reference = null, account = "1234", counterparty = "Sara Alemu"),
    Sample(CBE, "Dear Abebe You have successfully transferred ETB 100.00 from account 1**1234 to an other bank account () at . Service charge of ETB 10.00 and VAT(15%) of ETB 1.50 and Disaster Recovery(5%) of 0.50 with total of ETB 112.00. Your current balance is ETB 2,188.00. Thanks for Banking with CBE.", OUT, "112", "12", "2,188", null, "1234", "other bank"),
    Sample(CBE, "Dear Abebe A debit transaction of ETB 80.00. has occurred on your account 1**1234. Service charge of ETB 5.00 and VAT(15%) of ETB0.75 and Disaster Recovery(5%) of 0.25 with total of ETB86.00 .Your current balance is ETB2,102.00. Thanks for Banking with CBE.", OUT, "86", "6", "2,102", null, "1234"),
    // ATM fees the Totals pattern skips over, with no total stated.
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 100.00 at ATM. Service charge of ETB 2.00 and VAT(15%) of ETB 0.30. Your Current Balance is ETB 1,999.70.", OUT, "102.30", "2.30", "1,999.70", null, "1234"),
    // A charge the pattern does not name still counts, through the bank's own total.
    Sample(CBE, "Dear Abebe your Account 1*****1234 has been debited with ETB 100.00. Service charge of ETB 1.00 and VAT(15%) of ETB 0.15 and Other charge of ETB 0.05 with a total of ETB 101.20. Your Current Balance is ETB 148.80. $CBE_LINK", OUT, "101.20", "1.20", "148.80", CBE_REF, "1234"),

    // Awash
    Sample(AWASH, "Dear Customer, your account 01320xxxx5678 has been debited with ETB 250.00. Your current balance is ETB 1,000.00. https://awashpay.awashbank.com/receipt/ABC-123XYZ", OUT, "250", balance = "1,000", reference = "ABC-123XYZ", account = "5678"),
    Sample(AWASH, "You have sent ETB 300.00 To (01320xxxx9999). Transaction ID: TX123ABC. Available Balance is 700.00", OUT, "300", balance = "700", reference = "TX123ABC", counterparty = "01320xxxx9999"),
    Sample(AWASH, "Account 01320xxxx5678 has been debited with ETB-15.00 for charge applied on 2026-01-01 10:00. Current balance: ETB685.00", OUT, "15", balance = "685", reference = null, account = "5678"),
    Sample(AWASH, "Account 01320xxxx5678 has been Credited with ETB 400.00 from telebirr to Awash with reference CK12AB34 . Your balance now is ETB 1,085.00", IN, "400", balance = "1,085", reference = "CK12AB34", account = "5678"),
    Sample(AWASH, "You have transferred to other bank ETB 100.00 To Kebede (1000). Your available Balance is ETB 985.00. Receipt Link: https://awashpay.awashbank.com/OB-77AA", OUT, "100", balance = "985", reference = "OB-77AA", counterparty = "Kebede"),
    Sample(AWASH, "Telebirr Transfer of 85.00 ETB to Kebede A - 251900000000 completed. Your Balance is ETB 900.00. Receipt Link: https://awashpay.awashbank.com/TB-88BB", OUT, "85", balance = "900", reference = "TB-88BB", counterparty = "Kebede A"),
    Sample(AWASH, "Account 01320xxxx5678 has been Credited with ETB 100.00. Your balance now is ETB 1,000.00", IN, "100", balance = "1,000", reference = null, account = "5678"),
    Sample(AWASH, "You bought airtime worth ETB 50.00 for +251900000000. Balance is ETB 950.00. Receipt Link: https://awashpay.awashbank.com/-AT99CC.", OUT, "50", balance = "950", reference = "AT99CC", counterparty = "+251900000000"),
    Sample(AWASH, "Merchant payment of 120.00 ETB to Cafe One. Ref MP55DD. Receipt Link: https://awashpay.awashbank.com/x", OUT, "120", balance = null, reference = "MP55DD", counterparty = "Cafe One"),
    Sample(AWASH, "Account 01320xxxx5678 is Debited with ETB -30.00. Your balance now is ETB 800.00", OUT, "30", balance = "800", reference = null, account = "5678"),
    // Totals records this one as money spent.
    Sample(AWASH, "Account 01320xxxx5678 is Credited with ETB 60.00. Your balance now is ETB 860.00", IN, "60", balance = "860", reference = null, account = "5678"),
    Sample(AWASH, "You have transferred to CBE Amount 60.00 ETB To 1000123412341 (Kebede A). Your Balance is ETB 800.00. Receipt Link: https://awashpay.awashbank.com/OB-66EE", OUT, "60", balance = "800", reference = "OB-66EE", counterparty = "Kebede A"),

    Sample(AWASH, "Dear Customer, You have sent ETB 50.00 To 251900000000/WALLET by Transaction ID: 250101ABC charge- 2.00 VAT- 0.30 Date 2026-01-01 10:00:00 . Your Available Balance is 747.70. Get the receipt by link https://a.awashbank.com:8225/x You have earned 5 points. Note: Awash Bank will never ask for your PIN, password, or OTP.", OUT, "52.30", "2.30", "747.70", "250101ABC", counterparty = "251900000000/WALLET"),

    // Bank of Abyssinia
    Sample(BOA, "Dear Abebe, your account 1*****56 was debited with ETB 1,000.00. Available Balance: ETB 4,000.00. Receipt: https://cs.bankofabyssinia.com/slip/?trx=FT25001ABCDE12345", OUT, "1,000", balance = "4,000", reference = CBE_REF, account = "56"),
    Sample(BOA, "Dear Abebe, your account 1*****56 was credited with ETB 2,000.00 by Kebede A. Available Balance: ETB 6,000.00. Receipt: https://cs.bankofabyssinia.com/slip/?trx=FT25001ABCDE12345", IN, "2,000", balance = "6,000", reference = CBE_REF, account = "56", counterparty = "Kebede A"),
    Sample(BOA, "Your account 1*****56 has been credited with ETB 10.00 for transfer made by Kebede through Mobile Banking. Your available balance is ETB 6,010.00", IN, "10", balance = "6,010", reference = null, account = "56", counterparty = "Kebede"),
    Sample(BOA, "Your account 1*****56 has been debited with ETB 10.00 for account transfer you made through Mobile Banking. Your available balance is ETB 6,000.00", OUT, "10", balance = "6,000", reference = null, account = "56"),
    Sample(BOA, "Your account 1*****56 has been credited with ETB 5.00 for transfer made by through ATM. Your available balance is ETB 6,005.00", IN, "5", balance = "6,005", reference = null, account = "56"),

    Sample(BOA, "Dear Abebe, your account 1*****56 was credited with ETB 40.00 from Telebirr by Reference CA99ZZ. Available Balance: ETB 6,045.00. Receipt: https://a.bankofabyssinia.com/x", IN, "40", balance = "6,045", reference = "CA99ZZ", account = "56", counterparty = "Telebirr"),

    // Dashen
    Sample(DASHEN, "You have received ETB 100.00 from telebirr Ref No: 123456 on 01/01/2026 10:00:00 to your account '5012****011'. Your balance is ETB 600.00", IN, "100", balance = "600", reference = "123456", account = "011"),
    Sample(DASHEN, "ETB 50.00 has been debited from your account 5012****011 to telebirr on 2026-01-01 at 10:00:00. Your current balance is ETB 550.00. https://receipt.dashensuperapp.com/receipt/DS11FF", OUT, "50", balance = "550", reference = "DS11FF", account = "011"),
    Sample(DASHEN, "Your account '5012****011' has been credited with ETB 25.00 on 01/01/2026. Your current balance is ETB 575.00", IN, "25", balance = "575", reference = null, account = "011"),
    Sample(DASHEN, "Kebede has transferred ETB 25.00 to your account '5012****011' on 01/01/2026. Your current balance is ETB 600.00", IN, "25", balance = "600", reference = null, account = "011"),
    Sample(DASHEN, "Your account '5012****011' is debited with ETB 10.00 on 01/01/2026. Your current balance is ETB 590.00", OUT, "10", balance = "590", reference = null, account = "011"),
    Sample(DASHEN, "Your account 5012****011 has been debited with ETB 90.00 for airtime on 2026-01-01. Your current balance is ETB 500.00", OUT, "90", balance = "500", reference = null, account = "011"),

    // Zemen
    Sample(ZEMEN, "Your account 103xxxxxxx4321 has been credited with ETB 900.00 by transfer with reference ZM12AB on 01-Jan-2026. Current Balance is ETB 1,900.00", IN, "900", balance = "1,900", reference = "ZM12AB", account = "4321"),
    Sample(ZEMEN, "Birr 500.00 ATM cash withdrawal has been made from A/c No. 103xxxxxxx4321 on 01-Jan-2026. The A/c Available Bal. is Birr 1,400.00. https://share.zemenbank.com/rt/ZM34CD/pdf", OUT, "500", balance = "1,400", reference = "ZM34CD", account = "4321"),
    Sample(ZEMEN, "Birr 400.00 ATM cash withdrawal has been made from A/c No. 103xxxxxxx4321 on 01-Jan-2026. The A/c Available Bal. is Birr 1,000.00.", OUT, "400", balance = "1,000", reference = null, account = "4321"),
    Sample(ZEMEN, "Your account 103xxxxxxx4321 has been debited with ETB 100.00 on 01-Jan-2026. Current Balance is ETB 4,900.65. To view https://share.zemenbank.com/ft/ZM56EF", OUT, "100", balance = "4,900.65", reference = "ZM56EF", account = "4321"),
    Sample(ZEMEN, "Your account 103xxxxxxx4321 has been debited with ETB 50.00 for telebirr on 01-Jan-2026. Current Balance is ETB 850.00", OUT, "50", balance = "850", reference = null, account = "4321"),
    Sample(ZEMEN, "Your account 103xxxxxxx4321 has been credited with ETB 150.00 from other bank on 01-Jan-2026. Current Balance is ETB 1,000.00.", IN, "150", balance = "1,000", reference = null, account = "4321"),
    Sample(ZEMEN, "Birr 5,000.00 Inward RTGS transfer has been made to A/c No. 103xxxxxxx4321 on 01-Jan-2026. The A/c Available Bal. is Birr 6,000.00", IN, "5,000", balance = "6,000", reference = null, account = "4321"),
    Sample(ZEMEN, "Dear Customer, \nBirr 2000  IB Fund transfer has been made from A/c No. 103xxxxxxxx4321 to A/c of 1030000000009999 on 9-Jan-2026 . The A/c Available Bal. is Birr  4000.50  and the transaction Branch is Some Banking Center.", OUT, "2,000", balance = "4,000.50", reference = null, account = "4321", counterparty = "1030000000009999"),
    Sample(ZEMEN, "Dear Customer, \nBirr 3000 Miscellaneous- deposit has been made to A/c No 103xxxxxxxx4321 on 8-Jan-2026 . The A/c Available Bal.is Birr 7000.50 and the transaction Branch is Some Banking Center.\nThank you for banking with Zemen Bank", IN, "3,000", balance = "7,000.50", reference = null, account = "4321", counterparty = "Miscellaneous- deposit"),
    Sample(ZEMEN, "Dear Customer, \nBirr 300 ATM cash withdrawal has been made from A/c No. 103xxxxxxxx4321 on 8-Jan-2026 . The A/c Available Bal. is Birr 6700.50 and transaction ATM location is  other bank ATM .\nTo download your payment information click this link https://share.zemenbank.com/rt/ZM77GH/pdf", OUT, "300", balance = "6,700.50", reference = "ZM77GH", account = "4321"),
    Sample(ZEMEN, "Dear Customer, \nBirr 50 POS purchase has been made from A/c No. 103xxxxxxxx4321 on 8-Jan-2026 . The A/c Available Bal. is Birr 6650.50 .", OUT, "50", balance = "6,650.50", reference = null, account = "4321", counterparty = "POS purchase"),
    Sample(ZEMEN, "Dear Customer, Birr 300 ATM cash withdrawal which was made from A/c No.103xxxxxxxx4321 on 8-Jan-2026 has been reversed now. The A/c Available Bal. is Birr 6950.50 and transaction ATM location is other bank ATM.", IN, "300", balance = "6,950.50", reference = null, account = "4321", counterparty = "ATM cash withdrawal"),
    Sample(ZEMEN, "Dear Customer you have paid ETB 25.00 to Some School for fees for January from A/c No. 103xxxxxxxx4321 with reference ZM88JK on 9-Jan-2026. Your Current Balance is ETB 6,925.50. To download your payment information click this link https://share.zemenbank.com/x", OUT, "25", balance = "6,925.50", reference = "ZM88JK", account = "4321", counterparty = "Some School"),

    // Telebirr
    Sample(TELEBIRR, "Dear Abebe You have transferred ETB 100.00 to Kebede A (2519****0000) on 01/01/2026 10:00:00. Your transaction number is CA11AA. The service fee is ETB 0.87 and 15% VAT on the service fee is ETB 0.13. Your current E-Money Account balance is ETB 899.00.", OUT, "101", "1", "899", "CA11AA", counterparty = "Kebede A"),
    Sample(TELEBIRR, "You have transferred ETB 100.00 to Kebede A (2519****0000). Your transaction number is CA12AA. The service fee (including 15% VAT) is ETB 1.00. Your balance is ETB 798.00.", OUT, "101", "1", "798", "CA12AA", counterparty = "Kebede A"),
    Sample(TELEBIRR, "You have transferred ETB 97.00 to Kebede A (2519****0000). Your transaction number is CA13AA. The service fee is ETB 1.00. Your balance is ETB 700.00.", OUT, "98", "1", "700", "CA13AA", counterparty = "Kebede A"),
    Sample(TELEBIRR, "You have transferred ETB 100.00 to Kebede A (2519****0000). Your transaction number is CA14AA. Your balance is ETB 600.00.", OUT, "100", balance = "600", reference = "CA14AA", counterparty = "Kebede A"),
    Sample(TELEBIRR, "You have transferred ETB 97.70 successfully from yourtelebirr account 251900000000 to CBE on 01/01/2026. Your telebirr transaction number is CA15AA. The service fee is ETB 2.00 and 15% VAT on the service fee is ETB 0.30. Your current balance is ETB 500.00", OUT, "100", "2.30", "500", "CA15AA"),
    Sample(TELEBIRR, "You have transferred ETB 100.00 successfully from yourtelebirr account 251900000000 to CBE on 01/01/2026. Your telebirr transaction number is CA16AA. Your current balance is ETB 400.00", OUT, "100", balance = "400", reference = "CA16AA"),
    Sample(TELEBIRR, "You have transferred ETB 97.70 successfully from your telebirr account 251900000000 to Commercial Bank of Ethiopia account number 1000123412341 on 01/01/2026. Your telebirr transaction number is CA17AA. The service fee is ETB 2.00 and 15% VAT on the service fee is ETB 0.30. Your balance is ETB 300.00.", OUT, "100", "2.30", "300", "CA17AA", counterparty = "Commercial Bank of Ethiopia"),
    Sample(TELEBIRR, "You have transferred ETB 50.00 successfully from your telebirr account 251900000000 to Awash Bank account number 1000123412341 on 01/01/2026. Your telebirr transaction number is CA18AA. Your balance is ETB 250.00.", OUT, "50", balance = "250", reference = "CA18AA", counterparty = "Awash Bank"),
    Sample(TELEBIRR, "You have paid ETB 48.85 for goods purchased from 123456 - Cafe One on 01/01/2026 10:00:00. Your transaction number is CA19AA. The service fee is ETB 1.00 and 15% VAT on the service fee is ETB 0.15. Your balance is ETB 200.00.", OUT, "50", "1.15", "200", "CA19AA", counterparty = "123456 - Cafe One"),
    Sample(TELEBIRR, "You have paid ETB 48.85 to Water Office with Payment number 777 on 01/01/2026 10:00:00. The service fee is ETB 1.00 and 15% VAT on the service fee is ETB 0.15. Your transaction number is CA20AA. Your balance is ETB 150.00.", OUT, "50", "1.15", "150", "CA20AA", counterparty = "Water Office"),
    Sample(TELEBIRR, "You have paid ETB 10.00 for goods purchased from 123456 - Cafe One on 01/01/2026 10:00:00. Your transaction number is CA21AA. Your balance is ETB 140.00.", OUT, "10", balance = "140", reference = "CA21AA", counterparty = "123456 - Cafe One"),
    Sample(TELEBIRR, "You have paid ETB 10.00 to Water Office; Bill 55 on 01/01/2026 10:00:00. Your transaction number is CA22AA. Your balance is ETB 130.00.", OUT, "10", balance = "130", reference = "CA22AA", counterparty = "Water Office"),
    Sample(TELEBIRR, "You have received ETB 70.00 from Kebede A(2519****0000) on 01/01/2026 10:00:00. Your transaction number is CA23AA. Your current E-Money Account balance is ETB 200.00.", IN, "70", balance = "200", reference = "CA23AA", counterparty = "Kebede A(2519****0000)"),
    Sample(TELEBIRR, "You have received ETB 300.00 by transaction number CA24AA on 2026-01-01 10:00:00 from Commercial Bank of Ethiopia to your telebirr account 251900000000. Your current balance is ETB 500.00.", IN, "300", balance = "500", reference = "CA24AA", counterparty = "Commercial Bank of Ethiopia"),
    Sample(TELEBIRR, "Your request to withdraw ETB 100.00 from your telebirr account 251900000000 is done. The service fee (including 15% VAT) is ETB 2.00. Your transaction number is CA25AA. Your current balance is ETB 398.00.", OUT, "102", "2", "398", "CA25AA"),
    Sample(TELEBIRR, "Your request to withdraw ETB 96.00 from your telebirr account 251900000000 is done. Your transaction number is CA26AA. The service fee is ETB 2.00. Your balance is ETB 300.00.", OUT, "98", "2", "300", "CA26AA"),
    Sample(TELEBIRR, "You have paid ETB 20.00 for Daily 1GB purchase made for 0900000000 at 10:00. Your transaction number is CA27AA. Your current balance is ETB 280.00.", OUT, "20", balance = "280", reference = "CA27AA", counterparty = "Daily 1GB"),
    Sample(TELEBIRR, "You have received ETB 20.00 by transaction number CA28AA through Awash. Your current balance is ETB 300.00.", IN, "20", balance = "300", reference = "CA28AA"),
    Sample(TELEBIRR, "You have transferred ETB 20.00 to Kebede A on 01/01/2026. Your transaction number isCA29AA. Your balance is ETB 280.00.", OUT, "20", balance = "280", reference = "CA29AA", counterparty = "Kebede A"),
    Sample(TELEBIRR, "You have recharged ETB 30.00 airtime for 0900000000 on 01/01/2026 10:00:00. Your transaction number is CA30AA. Your balance is ETB 250.00.", OUT, "30", balance = "250", reference = "CA30AA", counterparty = "0900000000"),
    Sample(TELEBIRR, "Your account has been credited with ETB 5.00 cashback. Your current telebirr E-Money Account balance is ETB 255.00.", IN, "5", balance = "255", reference = null),
    Sample(TELEBIRR, "You have paid ETB 5.00 to School One with Payment number 888 on 01/01/2026 10:00:00. Your transaction number is CA31AA. Your balance is ETB 250.00.", OUT, "5", balance = "250", reference = "CA31AA", counterparty = "School One"),
    Sample(TELEBIRR, "You have paid ETB 6.00 for Parking on 01/01/2026 10:00:00. Your transaction number is CA32AA. Your balance is ETB 244.00.", OUT, "6", balance = "244", reference = "CA32AA", counterparty = "Parking"),
    Sample(TELEBIRR, "You have paid ETB 4.00 to pay bill for 5555 on 01/01/2026 10:00:00. Your transaction number is CA33AA. Your balance is ETB 240.00.", OUT, "4", balance = "240", reference = "CA33AA"),
    // Bill payment whose fee the Totals pattern skips over.
    Sample(TELEBIRR, "You have paid ETB 48.85 to Water Office; Bill 55 on 01/01/2026 10:00:00. Your transaction number is CA34AA. The service fee is ETB 1.00 and 15% VAT on the service fee is ETB 0.15. Your balance is ETB 190.00.", OUT, "50", "1.15", "190", "CA34AA", counterparty = "Water Office"),
    Sample(TELEBIRR, "Dear Abebe Your telebirr account 251900000000 has been debited with ETB 88.50 on 01/01/2026 10:00:00 at telebirr Agent 777. Your transaction number is CA35AA. The service fee is ETB 1.00 and 15% VAT on the service fee is ETB 0.50. Your current Account balance is ETB 100.00.", OUT, "90", "1.50", "100", "CA35AA", counterparty = "telebirr Agent 777"),
    Sample(TELEBIRR, "Dear Customer Your payment transaction CA35AA is reversed by CA36AA and your account is credited with ETB 90.00 on 01/01/2026 10:00:00. Your current balance is ETB 190.00.", IN, "90", balance = "190", reference = "CA36AA"),
    Sample(TELEBIRR, "Dear Abebe You have paid one-time fee of ETB 10.00 for Digital Card on 01/01/2026 10:00:00.Your transaction number is CA37AA. Your current balance is ETB 180.00.", OUT, "10", balance = "180", reference = "CA37AA", counterparty = "Digital Card"),
    Sample(TELEBIRR, "Dear Abebe You have paid ETB 9.00 for share purchased from Ethio telecom on 2026-01-01 10:00:00. The service fee (including 15% VAT) is ETB 1.00. Your transaction number is CA38AA. Your current balance is ETB ETB 170.00.", OUT, "10", "1", "170", "CA38AA", counterparty = "share purchased from Ethio telecom"),
    Sample(TELEBIRR, "Dear Abebe You have paid ETB 19.00 to School One with payment order number 12 on 2026-01-01 10:00:00. The service fee is ETB 1.00. Your transaction number is CA39AA Your current telebirr balance is ETB 150.00.", OUT, "20", "1", "150", "CA39AA", counterparty = "School One"),
)
