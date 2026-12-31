# Budget

A private budgeting app for Ethiopian banks and mobile money, for Android. It reads the transaction messages your bank already sends you by SMS, and shows what you spent and on what.

**It has no internet permission.** Android blocks it from opening any network connection, so it cannot send your messages anywhere itself. The code is here for you to check.

## What it does

- **Fills itself in** from bank SMS, new and old. You type nothing.
- **Sorts payments** into categories. You can correct it, and make a rule for a person or shop.
- **Your own categories,** with subcategories, and a budget for the month or for any category.
- **Knows what is not spending,** such as transfers between your own accounts and reversed payments. Bank fees are counted separately.
- **Hides amounts** each time you open it, until you tap Show.
- **Locks** with your fingerprint or the phone's PIN.
- **Keeps its history encrypted** on the phone, with password-protected backups you save where you like.

## Supported banks

Commercial Bank of Ethiopia, Telebirr, Bank of Abyssinia (including Apollo), Zemen Bank, Dashen Bank and Awash Bank. Messages must be in English.

Banks change their wording, and some formats are still missing. [Adding a format or a bank](CONTRIBUTING.md#add-a-message-format) is the most useful way to help.

## Get started

You need a phone with Android 13 or newer and, on the computer, JDK 21 and the Android SDK. [Android Studio](https://developer.android.com/studio) includes both. There is no iPhone version, because iOS does not let apps read SMS.

1. Clone the project, or your own fork of it, and open the folder in Android Studio.
2. On the phone, turn on [Developer options and USB debugging](https://developer.android.com/studio/debug/dev-options), then connect it.
3. Press Run.

Or from a terminal:

```bash
export JAVA_HOME=/path/to/jdk-21        # Android Studio's own one is in its jbr folder
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If something does not work:

- **The phone is not found on Ubuntu:** run `sudo apt install android-sdk-platform-tools-common`, then replug the phone.
- **SMS permission is blocked:** Android restricts it for apps installed from a downloaded file. In the phone's Settings, open Apps > Budget, then tap [Allow restricted settings](https://support.google.com/android/answer/12623953) in the menu. Installing from the computer avoids this.

**Uninstalling the app erases its history.** Make a backup in Settings first.

## Make it your own

Fork it and change what you like. If you share your version:

- **Change `applicationId`** in `app/build.gradle.kts`, so it can be installed next to this one. Leave `namespace` as it is.
- **Change the name** in `app/src/main/res/values/strings.xml`, and the icon in `app/src/main/res/drawable/ic_launcher*.xml`.
- **Sign it with your own key,** keep that key backed up, and keep it out of git. Without it, you cannot update the app on anyone's phone.
- **Check how you may distribute it.** Google Play only allows SMS access [as an exception](https://support.google.com/googleplay/android-developer/answer/10208820), and Google is extending [developer verification](https://developer.android.com/developer-verification/guides) to apps shared outside Play.

## More

- [CONTRIBUTING.md](CONTRIBUTING.md): the tests, the rules, and how to add a bank or message format
- [docs/DESIGN.md](docs/DESIGN.md): how it works, the security design, and what we learned from [Totals](https://github.com/detached-space/totals), the app that inspired this one

## Licence

[MIT](LICENSE). The message patterns from Totals and the other parts we use have their own licences, listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

This project is not connected to any bank. Check your bank's own statement before relying on a number.
