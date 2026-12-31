# Design

How Budget works and why it was built this way. To set up the project, start with the [README](../README.md).

## The approach

- **SMS is the data source.** We found no public account-data API or open-banking directive for Ethiopian banks. The nearest thing is the National Bank of Ethiopia's [regulatory sandbox directive](https://nbe.gov.et/files/fs-01-2026/). iOS does not let apps read SMS, so this is Android only.
- **Any app that does this must read SMS.** Writing our own does not remove that risk. What makes it safer is limiting what the app can do with the messages, and being able to read all of the code.
- **The main safeguard is leaving out the `INTERNET` permission.** Android then blocks the app from opening network connections, including from its libraries.

## Security design

### What this protects against

| Risk | Protection |
| --- | --- |
| The app or a library uploads data | No `INTERNET` permission, checked on every build |
| Someone nearby sees the screen | Amounts are covered until Show is tapped |
| Someone picks up the unlocked phone | Fingerprint or PIN lock, and a blank picture in the list of open apps |
| The database file is copied | SQLCipher, with its key protected by Android Keystore |
| Data leaks through cloud backup | Android backup disabled. The app's own backups are encrypted with a password before they leave it |
| A fake "bank" SMS | Exact sender match plus the balance check below |

It does not protect against a rooted or already compromised phone. An app without `INTERNET` can also still hand data to another app, for example by opening a browser link, so keep sharing code rare and easy to review.

### Permissions

```xml
<uses-permission android:name="android.permission.RECEIVE_SMS" />
<uses-permission android:name="android.permission.READ_SMS" />
<uses-permission android:name="android.permission.USE_BIOMETRIC" />

<!-- Strip these if a library tries to add them -->
<uses-permission android:name="android.permission.INTERNET" tools:node="remove" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" tools:node="remove" />
```

`RECEIVE_SMS` catches new messages. `READ_SMS` imports history and catches anything missed. `USE_BIOMETRIC` lets the app ask Android to check a fingerprint, which the app itself never sees. Android cannot limit either SMS permission to bank messages, so our code must: filter by sender inside the inbox query, and drop other senders before reading the message body.

Libraries can add permissions, so the build checks the merged manifest and stops if it finds one outside the approved list in `app/build.gradle.kts`.

### Encryption key

The database key is random and wrapped with a Keystore key. Using it does not require a fingerprint, or the app could not save a transaction while the phone is locked. The app lock protects the screens instead.

### App lock

- **It asks for a fingerprint, or the phone's PIN, pattern or password,** through Android's own window. `Lock.kt` holds the rules.
- **It locks** when the app is newly started, and after more than a minute away. Until then nothing else is drawn, and afterwards the same page is open again.
- **It is on by default.** Turning it off in Settings asks for the fingerprint or PIN first.
- **It needs a screen lock on the phone.** Without one, the app opens freely and Settings says why.
- **Anyone who knows the phone's PIN can open it.** Messages are still saved while it is locked.
- **Screenshots are still allowed,** so the user can take them. `FLAG_SECURE` would block them.

### Backups

The database key cannot leave the phone, so a backup is a separate file encrypted with a password. The user picks where it goes through Android's file picker, so the app still needs no internet permission.

- **Format:** documented at the top of `BackupFile.kt`. The key comes from the password (PBKDF2-HMAC-SHA256, 600,000 rounds) and the content is JSON, gzipped, under AES-256-GCM. Any tool that supports these can open it.
- **Contents:** every saved message row and the chosen senders. A new database column or table must be added to `BACKED_UP` in `MessageDatabase.kt`, or it is not backed up.
- **Saving** counts as a backup only after the file reads back identical.
- **Restoring** only adds what is missing, all or nothing.
- **A lost password cannot be recovered.**

## How it works

```text
New SMS ──> Receiver ──┐
                       ├──> Exact sender check ──> Drop OTPs ──> Parser ──> Encrypted database ──> UI
Inbox import ──────────┘                                           │
                                                                   └──> Needs review
```

- **Parser:** a plain Kotlin module with no Android code, so it can be tested quickly. It takes the sender, body and time, and returns a transaction or "unrecognised".
- **Duplicates:** each message is stored once, identified by a hash of its bank and text. Banks sometimes send a second message about the same transaction, which the balance check removes.
- **Balance check:** 86 of the 87 patterns capture the balance after the transaction. If `previous balance + credits - debits - fees` does not match, a message is missing, misread or fake. Whether the amount already includes fees varies by message.
- **Sorting:** `Sorter.kt` decides what each transaction was for, in this order: the user's choice for that one, the user's rule for that person or shop, a matching own transfer or refund, a guess from clear words such as "pharmacy", and otherwise "Not sorted". A message that is only a charge counts as a bank fee. A transfer to a named person that matches nothing else counts as "Sent to people".
- **Own transfers:** the same amount leaving one account and reaching another within an hour is not spending. If the received message names the sending bank, it can arrive up to a day later. A payment that is reversed within a week is not spending either.
- **Fees:** split from the payment and counted under "Bank fees", even for own transfers.
- **ATM withdrawals:** counted as spending under "Cash withdrawals". What the cash was spent on is not tracked.

### Categories

- **The user can add, rename, recolour and remove categories,** and split any of them into subcategories, one level deep. A payment can stay in the general category. The app's own four (bank fees, not sorted, money received, own transfers) are fixed.
- **`Categories.kt` holds the built-in list.** The `category` table holds only what the user changed or added.
- **Removing only marks a category.** Its payments still point at it, and `Categories.resolve` leads them on to wherever the user chose, so bringing it back undoes everything.
- **Budgets** can be set for the whole month, a category, a subcategory, or any mix. A category's total includes its subcategories.

### Screens

- **Four tabs:** Home, Payments, Categories and Settings. A page opened from a tab has a Back button, and tapping a tab always leads to its first page.
- **Home answers three questions at a glance:** how much was spent, what is left of the budget, and what it went on. A short "Getting started" list leads a new user through the first steps.
- **Payments has two views:** all payments of a month, and "To sort", which lists every unsorted name from all months, so one choice sorts all payments to it.

### Hiding amounts

- **Amounts are covered each time the app is opened or left,** so nobody nearby can read them. The Show button is at the top of every page. A switch in Settings turns this off.
- **Names, categories and percentages stay visible.** The app is still usable while covered.
- **Every amount on screen must be written by a function in `Money.kt`,** or it would not be covered.
- **The picture in Android's list of open apps is blank** while the switch is on.

### Look

- **Plain cards, one accent.** Green means something can be tapped. Red means only a problem, such as a budget that was passed.
- **Eight category colours are enough,** because nobody can tell 17 apart. Categories that share one have different icons. The colours and their order in `Dye.kt` were checked for colour blindness and for contrast on the light and dark cards. Check again before changing either.
- **Light and dark** themes are in `Theme.kt`. The choice is in Settings, and follows the phone by default.

### Main tables

| Table | Key fields |
| --- | --- |
| `message` | bank, sender, time, direction, total, fees, balance after, reference, account, counterparty, chosen category, text if not understood |
| `rule` | person or shop, category |
| `budget` | category or `TOTAL`, monthly limit |
| `category` | name, colour, icon, parent, removed, where its payments went |

Codes and adverts are never stored. Category ids, colour names and icon names are saved, so the ones in `Category.kt`, `Dye.kt` and `Icons.kt` must not be renamed.

## Tools

| Part | Choice | Why |
| --- | --- | --- |
| App | Kotlin and Jetpack Compose | Direct access to SMS and Keystore, and fewer third-party plugins |
| Database | [`net.zetetic:sqlcipher-android`](https://github.com/sqlcipher/sqlcipher-android), used directly | Maintained encrypted SQLite. Room would add a code generator for very few tables |
| Tests | JUnit | Runs parser tests without a phone |

We chose this over Flutter because Flutter needs `INTERNET` in debug builds and brings more third-party code, and the SMS receiver would have to be Kotlin anyway.

## Decisions worth knowing

- **Target API 36, not 37.** For apps targeting Android 17 (API 37), [SMS containing one-time codes are delayed by three hours](https://developer.android.com/about/versions/17/behavior-changes-17). Normal transaction alerts should not be affected, but Google does not say so explicitly.
- **The app never deletes a database it cannot open.** SQLCipher does that by default, so `MessageDatabase.kt` replaces that behaviour and the app shows an error instead.
- **Uninstalling the app erases the saved history,** because the key goes with it. Only a backup survives.
- **Missed messages** are picked up from the inbox the next time the app is opened, so there is no background job.

## What we learned from Totals

[Totals](https://github.com/detached-space/totals) is an MIT-licensed Flutter app that does the same job. These notes are from reading its source at commit `c098cb9`. We found no code that uploads the SMS inbox, but there are design choices to avoid.

| Finding in Totals | What we do instead |
| --- | --- |
| Requests `INTERNET`, plus `SEND_SMS` and `CALL_PHONE` ([manifest](https://github.com/detached-space/totals/blob/c098cb9/app/android/app/src/main/AndroidManifest.xml#L4-L7)) | Request only `RECEIVE_SMS`, `READ_SMS` and `USE_BIOMETRIC` |
| "Verify payment" sends the account number and reference, or a receipt image, to a [remote server](https://github.com/detached-space/totals/blob/c098cb9/app/lib/screens/verify_payments_page.dart#L362), although its README says data never leaves the device | No remote features |
| Has a [Shorebird config](https://github.com/detached-space/totals/blob/c098cb9/app/shorebird.yaml) with auto-update left on. Builds made with Shorebird [download new code at launch](https://docs.shorebird.dev/code-push/update-strategies/) | Code changes only when we install a new APK |
| Downloads its [parsing rules](https://github.com/detached-space/totals/blob/c098cb9/app/lib/services/sms_config_service.dart#L156) without a signature check | Rules ship inside the APK |
| The optional web dashboard listens on [every network interface](https://github.com/detached-space/totals/blob/c098cb9/app/lib/local_server/server_service.dart#L196) with no login | No web server |
| Stores unrecognised messages from bank senders [in full](https://github.com/detached-space/totals/blob/c098cb9/app/lib/services/sms_service.dart#L401), in an unencrypted database | Encrypt the database, never store OTP messages, delete unrecognised text once resolved |

It also has three bugs worth not repeating:

- **Loose sender matching.** It checks whether the sender [contains](https://github.com/detached-space/totals/blob/c098cb9/app/lib/services/sms_service.dart#L238) a bank code. Telebirr's code is `127`, so a text from `+251912712345` counts as Telebirr. Match the whole sender ID.
- **Lost transactions.** For Awash, Telebirr and M-Pesa, if no account has been added yet, the [account lookup](https://github.com/detached-space/totals/blob/c098cb9/app/lib/services/sms_service.dart#L460-L463) fails before the transaction is saved. Save first, then link the account.
- **Money stored as decimals.** Amounts are [floating point](https://github.com/detached-space/totals/blob/c098cb9/app/lib/database/database_helper.dart#L68), which causes rounding errors. Store whole santim (1 birr = 100 santim).

### What we reuse

[`sms_patterns.json`](https://github.com/detached-space/totals/blob/c098cb9/app/assets/sms_patterns.json) is the most valuable part: 87 regex patterns.

| CBE | Awash | BOA | Dashen | Zemen | Telebirr | NIB | M-Pesa |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 14 | 11 | 5 | 6 | 8 | 26 | 4 | 13 |

The patterns for the supported banks are in `MessagePatterns.kt`, with our fixes listed at the top and the licence in [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md). Formats Totals lacks are in `NewerPatterns.kt`. Banks change their wording, so expect to add more.
