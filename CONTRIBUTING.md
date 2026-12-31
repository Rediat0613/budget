# Contributing

Fixes, message formats and new banks are welcome. Set the project up with the [README](README.md) first. [docs/DESIGN.md](docs/DESIGN.md) explains how the parts work.

## Never share a real bank message

Real messages contain names, balances, account digits and receipt links. That goes for code, tests, issues and screenshots.

- **Replace every name, number, reference and link** with an invented one before using a message anywhere.
- **To report a problem,** use Settings > Report for fixing problems in the app. It shows counts and message wording, with names and amounts hidden. Read it through before posting it.

## Layout

| Folder | Contents |
| --- | --- |
| `parser/` | Plain Kotlin, no Android code: banks, message formats, balance check, sorting and monthly totals |
| `app/` | The Android app: SMS receiver, inbox reading, encrypted storage and screens |

## Tests

The parser tests need no phone:

```bash
./gradlew :parser:test
```

The app tests need an emulator. **Do not run them on a phone that holds your own data.**

```bash
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w app.budget.et.test/androidx.test.runner.AndroidJUnitRunner
```

If you changed `applicationId`, use it in place of `app.budget.et` in the last line.

## Add a message format

1. Add an invented message with the same wording to `parser/src/test/kotlin/app/budget/parser/Samples.kt`, with the amounts you expect. Run the tests and see it fail.
2. Add a pattern to `NewerPatterns.kt`. The named groups are what gets read, such as `amount`, `balance`, `receiver`, `reference` and `serviceCharge`. The first pattern that matches wins.
3. Run the tests again. They also check that the other formats still read the same.

## Add a bank

1. Add it to `Bank.kt`, with its exact sender name as the phone shows it. Saved data uses the entry's name, so never rename one later.
2. Add its message formats as above.

The app picks it up from there, including in Settings.

## Rules that protect people

- **No internet permission.** The build stops if the app or a library asks for a permission outside the list in `app/build.gradle.kts`. A new one needs a good reason in the pull request.
- **Match the whole sender name,** never part of it. Otherwise anyone could fake a bank message.
- **Money is whole santim** (1 birr = 100 santim), never a decimal type.
- **Write every amount on screen with a function in `Money.kt`,** or it stays visible when amounts are hidden.
- **Add new tables and columns to `BACKED_UP`** in `MessageDatabase.kt`, or backups leave them out.
- **Never rename saved ids:** categories in `Category.kt`, colours in `Dye.kt` and icons in `Icons.kt`.
