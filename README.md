# My Finance Tracker

A local-first Android personal finance tracker. It keeps a ledger of income and expenses
across multiple bank accounts plus a built-in Cash source, can suggest transactions parsed
from bank SMS (with a review step before anything questionable is saved), and never uploads
anything anywhere.

For current usage and all added finance tools, see [APPLICATION_GUIDE.md](APPLICATION_GUIDE.md).

It also tracks money lent and borrowed (with due-date reminders), charts spending, takes voice
input, can be locked with a fingerprint or PIN, and backs up to a file you control.

## 1. Architecture overview and assumptions

**Stack:** Kotlin, Jetpack Compose (Material 3), Room, Kotlin Coroutines/Flow, Navigation
Compose. No Hilt/Koin — a single hand-written `AppContainer` wires the repository and
preferences, which is simple enough for an app this size and easy to read without DI
framework knowledge.

**minSdk 26 (Android 8.0), targetSdk/compileSdk 35 (Android 15).** Adaptive icons (API 26+)
are used directly, so no legacy per-density icon set is needed.

**Layers:**

- **`data/model`** — Room entities (`AccountEntity`, `TransactionEntity`,
  `SmsIdentifierEntity`, `PendingTransactionEntity`, `LoanEntity`) and enums.
- **`data/dao`** — Room DAOs, one per entity group.
- **`data/db`** — `AppDatabase` (seeds a built-in "Cash" account on first run) and type
  converters.
- **`data/repository`** — `FinanceRepository` is the *only* class that touches Room. Every
  read is exposed as a `Flow`; every write validates its input (positive amount, account
  exists, non-empty name) and throws `IllegalArgumentException` with a user-facing message on
  failure, which ViewModels catch and surface via Snackbar.
- **`sms`** — `SmsParser` (pure function, regex-based extraction, no Android dependencies, so
  it's unit-testable), `DedupeUtil` (duplicate fingerprinting), `SmsReceiver`
  (`BroadcastReceiver` for live messages), `InboxScanner` (on-demand inbox scan).
- **`ui`** — one package per feature (`dashboard`, `accounts`, `transactions`, `sms`,
  `settings`), each with a `ViewModel` (exposes `StateFlow<UiState>`) and one or more
  `@Composable` screens.
- **`reminders`** — `LoanReminders` (which loans need a nudge and how it's worded, pure Kotlin)
  and `LoanReminderReceiver` (one inexact alarm a day, between 9 and 10 am).
- **`data/backup`** — `BackupCodec`, encrypted backup support, and CSV export. The backup codec checks the whole file before
  anything is restored.
- **`notifications`** — local notifications for the review queue and due loans. SMS content is
  never included. Loan names and amounts are hidden when app lock is on.

**Core design decisions baked into the code, and why:**

- **The app is the ledger, not the bank.** `AccountEntity.openingBalance` is optional and
  user-entered. Every balance or total shown anywhere is computed by summing recorded
  transactions (see `SummaryCard`, which explicitly labels this as "calculated from recorded
  transactions, not a live bank balance"). The app never claims to fetch a real-time balance.
- **SMS content is not retained as a rule.** `TransactionEntity.originalMessage` is null
  unless the user explicitly checks "Keep the original message text" on the review screen.
  `PendingTransactionEntity.rawMessageBody` holds the text only until the user resolves that
  review item (accept or dismiss), at which point the row — and the text with it — is deleted.
- **Auto-add vs. review is a deliberate, narrow gate.** An SMS is added to the ledger directly,
  without a review step, only when *all* of these hold: the parser found both an amount and a
  clear debit/credit direction, it found an explicit date in the text (not just "assume now"),
  exactly one account's registered SMS sender pattern matches, and no existing transaction or
  pending item has the same duplicate fingerprint. Anything short of that — ambiguous
  direction, no date, sender matches zero or multiple accounts, or a possible duplicate — is
  queued in `pending_transactions` for the user to confirm or correct. See
  `FinanceRepository.processIncomingSms`.
- **Never fabricate.** The parser (`SmsParser.parse`) returns `null` — not a guess — for OTPs,
  promotional messages, balance-only alerts, and any message without both a parsable amount
  and a transaction verb. See `SmsParserTest` for the behavior this guarantees.
- **Duplicate detection is a heuristic, told to the user as one.** `DedupeUtil.fingerprint`
  hashes sender + direction + amount + calendar day + reference number (when present). The
  review screen (`SmsReviewDetailScreen`) shows the suspected duplicate side-by-side rather
  than silently merging or silently blocking.

- **An account balance has a start date.** Balance = opening balance + every transaction and transfer dated on
  or after the opening date. Earlier ones (say, from a 90-day inbox scan) are treated as already
  included. Without an opening balance the app shows net recorded movement and says so.
- **Loans are a separate ledger.** They never change account balances or income/expense totals.
- **Restore is all-or-nothing.** It replaces everything in one database transaction, so a failure
  leaves the existing data unchanged. Backups can be password encrypted or plain JSON and leave out the
  review queue because that holds full message text.

**Assumptions made:**

- One currency, shown as "Rs" with lakh grouping. NPR, INR and Rs amounts in SMS are all read as
  that currency; nothing is converted.
- "Remove" a bank account is implemented as either **archive** (hide, keep transactions, fully
  reversible) or **permanent delete** (cascades to its transactions, confirmed with an exact
  count shown first). The built-in Cash account can be edited, but not archived or deleted.
- No encryption beyond Android's standard per-app sandboxing is implemented, and the app never
  claims otherwise (see the Settings screen's Privacy & Security text). `android:allowBackup`
  is `false`, so the database is never included in Android's cloud/device-transfer backup.
- No ads or analytics SDKs are included. No `INTERNET` permission is requested at all.

## 2. Project structure

```
MyFinanceTracker/
├── build.gradle.kts, settings.gradle.kts, gradle.properties
├── gradle/libs.versions.toml              (version catalog)
├── gradle/wrapper/                        (Gradle 8.9 wrapper — already generated & tested)
├── local.properties                       (sdk.dir — create this yourself, see below)
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/myfinancetracker/
        │   │   ├── MainActivity.kt, FinanceApp.kt, AppContainer.kt
        │   │   ├── data/
        │   │   │   ├── model/      AccountEntity, TransactionEntity, SmsIdentifierEntity,
        │   │   │   │              PendingTransactionEntity, Enums
        │   │   │   ├── dao/        AccountDao, TransactionDao, PendingTransactionDao
        │   │   │   ├── db/         AppDatabase, Converters
        │   │   │   └── repository/ FinanceRepository, AccountMatch
        │   │   ├── sms/            SmsParser, ParsedSms, DedupeUtil, SmsReceiver, InboxScanner
        │   │   ├── notifications/  NotificationHelper
        │   │   ├── util/           CurrencyFormat, DateUtil, Categories, AppPreferences
        │   │   └── ui/
        │   │       ├── theme/      Color, Type, Theme
        │   │       ├── navigation/ Destinations, FinanceNavHost
        │   │       ├── components/ CommonComponents (SummaryCard, TransactionRow, ConfirmDialog…)
        │   │       ├── dashboard/  DashboardViewModel, DashboardScreen, TransactionFilter
        │   │       ├── accounts/   AccountsViewModel, AccountsScreen, AccountEditScreen
        │   │       ├── transactions/ TransactionViewModel, ManualEntryScreen, TransactionDetailScreen
        │   │       ├── sms/        SmsReviewViewModel, SmsReviewListScreen,
        │   │       │              SmsReviewDetailScreen, SmsPasteScreen
        │   │       └── settings/   SettingsViewModel, SettingsScreen
        │   └── res/                 values/strings.xml, themes.xml, colors.xml,
        │                            drawable/ic_launcher_foreground.xml,
        │                            mipmap-anydpi-v26/ic_launcher*.xml
        └── test/java/com/example/myfinancetracker/SmsParserTest.kt
```

## 3. Source code

All of it is in the file tree above — there are no "add code here" placeholders anywhere in
the project. `FinanceRepository.kt`, `SmsParser.kt`, and `AppDatabase.kt` are the places to
start reading if you want to understand how a message turns into a transaction.

## 4. Setup and build instructions

### Option A — Android Studio (recommended)

1. Install Android Studio (Ladybug or newer).
2. **File → Open**, select the `MyFinanceTracker` folder.
3. Let Gradle sync. Studio will use its own bundled JDK 17+ and will prompt to install the
   Android SDK Platform 35 and Build-Tools 35.0.0 if you don't already have them — accept it.
4. Run ▶ on an emulator or device (API 26+), or **Build → Build APK(s)** to get a debug APK
   without running it.

### Option B — command line

Requires: JDK 17 or newer on `PATH`/`JAVA_HOME`, and an Android SDK with Platform 35 and
Build-Tools 35.0.0 installed (the `sdkmanager` that ships in Android Studio, or the standalone
command-line tools, can install these: `sdkmanager "platform-tools" "platforms;android-35"
"build-tools;35.0.0"`).

```bash
echo "sdk.dir=/path/to/your/Android/sdk" > local.properties
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. This exact sequence
was run in this environment against a freshly installed SDK and succeeded (`BUILD SUCCESSFUL`,
APK produced, no manual fixes needed beyond what's already in this repo).

To run the unit tests: `./gradlew testDebugUnitTest`. The on-device tests (database migrations,
restore, permission and picker launches) need an emulator or a spare phone:
`./gradlew connectedDebugAndroidTest`. **That command uninstalls the app when it finishes, which
deletes its data, so don't run it on the phone you really use.**

### Signing

The debug build uses the standard Android debug keystore (auto-generated, debug-only — not
suitable for distribution). No release signing config is included; add one in
`app/build.gradle.kts` under `signingConfigs` if you intend to distribute a release build.

## 5. Permissions and platform/distribution limitations

- **`RECEIVE_SMS`** — requested only when the user turns on "Automatically track new bank
  messages" in Settings, after an in-app rationale dialog. Gates the `SmsReceiver` broadcast
  receiver; Android will not deliver `SMS_RECEIVED` to the app without it.
- **`READ_SMS`** — requested only when the user taps "Scan inbox" in Settings, after a separate
  rationale dialog. Used for a single on-demand read of the last 90 days of the inbox; the app
  never scans in the background.
- **`POST_NOTIFICATIONS`** (Android 13+) — requested only if the user taps "Enable review
  notifications". Without it, the review queue still works; the user just won't get a system
  notification nudging them to open it.
- **`USE_BIOMETRIC`** and **`RECEIVE_BOOT_COMPLETED`**: granted at install, never prompted for. Used
  for app lock, and to re-arm the daily loan check after a restart.
- **No `INTERNET` permission is declared at all.**

**Google Play distribution limitation (important):** Google Play's "Permissions used to
access SMS or Call Log" policy restricts `RECEIVE_SMS`/`READ_SMS` to apps whose **core,
primary function** requires it (e.g., a default SMS handler, a verification/2FA app, a backup
app) — and requires a Play Console permissions declaration form. A general personal-finance
tracker almost certainly would not qualify for that exception, and attempting to publish this
app to the Play Store as-is would likely get it rejected unless real SMS parsing were removed
entirely. This is a Play Store distribution policy, not a technical restriction, and the app
is built to respect it rather than route around it:

- SMS tracking is strictly opt-in and clearly explained before the permission prompt.
- The **paste-a-message fallback** (`SmsPasteScreen`) works with zero SMS permissions and
  exercises the exact same parsing/review/dedupe pipeline, so the app's core value isn't lost
  without SMS access — someone can still copy a bank SMS and paste it in.
- If you intend to distribute via Play, the realistic paths are: (a) ship without
  `RECEIVE_SMS`/`READ_SMS` and rely on the paste flow only, (b) distribute outside Play
  (direct APK, F-Droid, enterprise/MDM channel) where this restriction doesn't apply, or (c)
  pursue Play's permission-declaration exception if you can credibly argue SMS parsing is this
  app's core function.
- There is no way, and this project makes no attempt, to read SMS without the user explicitly
  granting `RECEIVE_SMS`/`READ_SMS` — Android enforces this at the OS level regardless of
  manifest declarations.

## 6. Manual test checklist

Run through this on a device or emulator (API 26+) after installing the debug APK.

**Accounts**
- [ ] Create two bank accounts with different names/bank names; confirm a "Cash" account
      already exists and cannot be deleted (no delete option shown for it).
- [ ] Edit an account's name and bank name; confirm changes persist after closing/reopening
      the app.
- [ ] Archive an account; confirm it disappears from the account picker in Manual Entry but
      its past transactions still show in the combined Dashboard list and still count toward
      totals. Unarchive it and confirm it reappears in the picker.
- [ ] Add a transaction to an account, then try to delete that account: confirm the dialog
      states the exact number of transactions that will also be deleted before you confirm.

**Manual entry**
- [ ] Add a cash expense (account = Cash) with a category and a note; confirm it appears in
      the Dashboard list labeled "Cash" and in the summary totals.
- [ ] Add a cash income with no note (note is optional) — confirm it saves fine.
- [ ] Try to save a transaction with amount `0` or empty amount — confirm it's rejected with a
      message and nothing is saved.
- [ ] Edit an existing transaction's amount and account; confirm the change is reflected
      everywhere (detail screen, dashboard list, totals).
- [ ] Delete a transaction; confirm the confirmation dialog appears and the item is gone
      afterward.

**Combined vs. per-account views**
- [ ] With transactions in two different bank accounts plus Cash, confirm the Dashboard's "All
      accounts" view shows all of them with the correct account name on each row.
- [ ] Filter by a single account; confirm only that account's transactions and totals show.
- [ ] Filter by Income only, then Expense only; confirm the list and totals update correctly.

**SMS permission and fallback**
- [ ] In Settings, tap the SMS tracking toggle, read the rationale dialog, then **deny** the
      permission prompt. Confirm the app doesn't crash, the toggle turns back off, and a
      message explains the paste fallback.
- [ ] Re-enable and **grant** `RECEIVE_SMS` this time; confirm the toggle stays on.
- [ ] Without granting any SMS permission, use **Review queue → paste icon** to paste a
      sample bank SMS (e.g. `"Rs.500 debited from a/c XX1234 on 12-12-26 at TEST MERCHANT.
      Ref 111222"`). Confirm it's processed (auto-added or queued, depending on whether a
      matching account/sender exists).

**Ambiguous SMS review**
- [ ] Paste a message with an amount and a direction but no date, e.g. `"Rs.250 spent on your
      card at CAFE"`. Confirm it lands in the review queue with a "Needs details" chip, and
      that the review screen lets you set the date, account, and category before accepting.
- [ ] Paste something that's clearly not a transaction, e.g. an OTP (`"Your OTP is 445566. Do
      not share."`) or a plain balance alert (`"Available balance is Rs.2000"`). Confirm
      nothing is added and nothing shows up in the review queue.
- [ ] From the review screen, dismiss an item instead of accepting it; confirm it disappears
      from the queue and no transaction was created.

**Duplicate detection**
- [ ] Paste the same bank SMS twice (same amount, date, reference). Confirm the second attempt
      is flagged — either as "already queued" or, if the first was already accepted, shown as
      a possible duplicate on the review screen comparing it to the existing transaction.
- [ ] From that duplicate warning, confirm you can still choose to add it anyway if it's
      genuinely a separate transaction.

**Balances, search, lending, backup**
- [ ] Set an opening balance with a date; confirm only transactions from that date on change it.
- [ ] Search for a word from an old transaction; confirm it's found whatever period is selected.
- [ ] Add a loan with a due date; confirm the notification prompt appears and the due label shows.
- [ ] Tap the share icon on money you lent; confirm the message is right before sending it.
- [ ] Save a backup, change something, restore it; confirm everything is back as it was.

**General**
- [ ] Force-close and reopen the app; confirm all accounts and transactions are still present
      (local persistence).
- [ ] In Settings, use "Erase all app data"; confirm the double confirmation, and that
      afterward only the fresh Cash account remains.
