# My Finance Tracker — application guide

This guide describes the Android application as implemented in this repository. It covers what a user can do, how the main calculations and automation work, where data is stored, and how to build and test the project. The existing [README](README.md) contains additional design notes and a manual test checklist.

## At a glance

My Finance Tracker is a local personal finance ledger for Android. You can record income and expenses against bank accounts or the built-in **Cash** source, review transactions suggested from bank SMS, see spending charts, and track money lent or borrowed. The app does not connect to banks or fetch live balances. Its figures come from the entries stored on the device.

| Area | What it provides |
| --- | --- |
| Home | Transaction and transfer history, income/expense/net summary, search, filters, manual and voice entry, review and recurring badges, filtered CSV export |
| Accounts | Bank account setup, Cash source, calculated balances, archive/unarchive, deletion |
| Insights | This-month category breakdown and six-month income/expense trend |
| Lending | Separate lent/borrowed records, due dates, settlement, reminders, shareable reminder text |
| Settings | Finance tools, SMS permissions, app lock, screenshot protection, encrypted or plain backup/restore, CSV export, erase |

## Requirements and installation

- Android **8.0 / API 26** or newer. The project compiles and targets API 35.
- To build: JDK 17 or newer, Android SDK Platform 35, Build-Tools 35.0.0, and the included Gradle wrapper.
- Open the project directory in Android Studio and run the `app` configuration, or build from a terminal:

  ```bash
  ./gradlew assembleDebug
  ```

  The APK is produced at `app/build/outputs/apk/debug/app-debug.apk`. If Gradle cannot find the SDK, set `sdk.dir` in your own `local.properties` or configure `ANDROID_HOME`. The debug application ID has a `.debug` suffix, so a debug installation is separate from a release installation.

- Local unit tests: `./gradlew testDebugUnitTest`. Device tests: `./gradlew connectedDebugAndroidTest` on an emulator or disposable test device. The instrumented test run may uninstall its test app and erase that installation's data.
- Release signing is not configured in the repository.

## First-use walkthrough

1. Open **Accounts**. A built-in **Cash** account is already present. Add a bank account with the `+` button if you want to track one.
2. Give the account a name. Optionally enter its bank name, account ending, opening balance and date, and SMS sender IDs. Save it.
3. Open **Home** and tap **Add** to record an expense, income, or self bank transfer. A transfer moves money between your own accounts without changing income or expense.
4. Use the Home period, account, and type controls to inspect entries. Open **Insights** for charts and **Lending** for separate IOU records.
5. If you want bank-message suggestions, configure SMS access in **Settings** or paste a message from the **Review queue**. Check queued items before adding them.
6. Use **Settings → Save encrypted** to keep a password-protected copy of your ledger outside the app. Keep the password: it cannot be recovered.

## Everyday use

### Home: transactions and totals

The Home list combines transactions and transfers in date order, including history from archived accounts. The summary displays **income**, **expense**, and **net = income − expense** for ordinary transactions currently shown by the filters. Transfers do not count as income or expense. Its default period is **This month**; other choices are **Last month**, **Last 3 months**, and **All time**. You can also select one account or show only income or expenses. Use **More → Export filtered CSV** to export the current ledger.

The search icon searches across all dates, regardless of the selected period. It looks through category, note, counterparty, reference ID, and account name. Every word in the query must appear somewhere in that combined text. The account and income/expense filters still apply while searching. Totals then describe the search results.

Tap a transaction to view its amount, type, account, date, category, note, and any available SMS details. From its detail screen you can edit, delete, or **Make this a self bank transfer**. Conversion replaces the expense or income with one transfer. If the other bank already recorded the same movement, select its matching entry too so both are replaced. For new entries, tap **Add** and choose **Expense**, **Income**, or **Self bank transfer**.

**Add → Voice entry** starts the device's speech input activity. The app extracts a possible amount, income/expense direction, and account name from the recognized sentence, then opens the regular entry form with those values filled in. **Nothing is saved until you review the form and tap Save.** The feature requires a speech input app available on the device.

### Accounts and balances

The **Accounts** tab lists the built-in Cash source and user-created bank accounts. Add a bank account with `+`; edit an account from its overflow menu. A bank account may have an optional bank name, account ending, opening balance, date of that balance, and several SMS sender patterns. Sender patterns help identify which account a bank alert belongs to. Cash can be edited, but cannot be archived or deleted.

An account's **calculated balance** uses the user-entered opening balance plus recorded income minus recorded expenses, with outgoing transfers subtracted and incoming transfers added, dated on or after the opening date. Transactions and transfers before that date are treated as already included in the opening balance. Without an opening balance, the account shows **Balance unknown** and its net recorded movement separately. The total above the list adds known balances from active banks and Cash only; it says **Incomplete** when an active account has no opening balance. These are locally calculated figures, not live bank balances. Amounts are shown as `Rs` with lakh/crore grouping and two decimals; there is no currency conversion.

Archiving a bank account hides it from active account pickers and removes it from the active balance total while preserving its past transactions. Unarchiving reverses this. Permanent deletion removes the account and its linked transactions; the confirmation dialog displays the transaction count first. Deleting a transaction or account affects the calculated figures immediately.

### Insights

**Insights** groups this month's transactions by category. You can switch the category chart between expenses and income. Entries without a category appear as **Uncategorized**, and small categories beyond the displayed chart palette are grouped as **Other**. A separate chart compares recorded income and expenses for the current month and the preceding five months. These charts use ledger transactions, not bank data, and the loan ledger is excluded.

Monthly expense limits can be set in **Settings → Open finance tools → Budgets**. That screen shows each category's current-month spending and remaining amount. Budget figures update when transactions change. You can enable a local notification when a category first exceeds its limit in a month; notifications require Android notification access.

### Lending and borrowing

**Lending** records who owes you and whom you owe. Use **+ Lend** or **+ Borrow** to enter a person, amount, date, optional due date, and note. The due date cannot precede the loan date. Entries are grouped by the person's name. The screen shows remaining unsettled totals for **You are owed** and **You owe**, plus a net position for each person. You can edit, delete, or mark an entry settled; settled entries remain in history but no longer count toward unsettled totals. **Manage repayments** opens the finance tools, where partial payments can be recorded, edited, or deleted. A repayment reduces the amount outstanding and marks a loan settled when fully repaid. Lent entries offer a share action that opens Android's share sheet with reminder text for you to inspect or edit before sending.

Lending is intentionally a **separate ledger**. Creating or settling a loan does not alter any account balance or Home income/expense total. If money actually moved through an account, record that movement as a regular transaction too if you want it reflected in the account ledger.

### Finance tools

Open **Settings → Open finance tools** to reach these additional workflows:

- **Transfers:** Pick two active accounts, amount, date, and optional note. The source balance falls and destination balance rises; Home income/expense totals are unchanged. Transfer history appears on Home and in Finance tools. You can also add a transfer from Home or classify an SMS during review as a transfer. Deleting an account also deletes transfers linked to it.
- **Repayments:** Select a loan and record a partial payment. Total repayments cannot exceed the loan amount. These entries do not move bank or Cash balances on their own.
- **Budgets:** Set one monthly expense limit per category. The screen shows this month's recorded expense, remaining amount, or overage.
- **Recurring:** Create daily, weekly, or monthly schedules for an account, amount, direction, category, and note. When due, a badge appears on Home. Open Finance tools to **Confirm** or **Skip** an occurrence. Confirmation creates one transaction; opening the app never creates it automatically. A monthly schedule on the 31st uses the last day of a shorter month and returns to the 31st when possible.
- **Reconcile:** Enter a dated statement balance for an account with an opening balance. The screen shows the difference from the calculated balance and recent entries to inspect. **Save comparison** records the snapshot; **Adjust** also adds an explicitly labeled income/expense adjustment transaction for the difference.
- **Rules:** Match a case-insensitive sender or merchant text fragment to a category. Higher numeric priority wins. A rule can suggest a category during SMS review, where you can change it; a qualifying auto-added SMS can also receive that category. Rules do not increase SMS parsing confidence.

For unsettled loans with due dates, the app schedules a local check around 9–10 a.m. It can notify on the due day and then weekly while overdue. The check can catch up after a missed day. The reminder alarm is scheduled again when the app process starts, including after a device restart. Notifications must be enabled to receive the alert. When app lock is enabled, loan names and amounts are omitted from the notification text.

## Bank-message workflow

### Three ways to supply a message

1. **New incoming SMS:** In **Settings**, enable automatic bank-message tracking and grant `RECEIVE_SMS`. Android then delivers incoming messages to the app's receiver.
2. **Existing inbox:** Tap **Scan inbox** in Settings and grant `READ_SMS`. This is a one-time, user-initiated scan of inbox messages from the last **90 days**. The result reports how many messages were scanned, auto-added, queued, or ignored.
3. **Paste:** Open the **Review queue**, tap the paste icon, enter optional sender text and the bank message, then tap **Process message**. This works without either SMS permission.

All three routes call the same repository ingestion method. The parser looks for a transaction word, amount, optional explicit date, reference, account ending, and counterparty. It recognizes several `Rs`/`INR`/`NPR` amount formats. Messages without a usable amount or transaction verb, including OTP and promotional messages, are ignored. The parser is conservative and may fail to recognize some bank formats; users can always enter a transaction manually.

### Automatic addition versus review

A parsed message is added automatically only when it has a clear income/expense direction, an explicit parseable date, one matched account, and no existing transaction with the same duplicate fingerprint. Otherwise it is placed in the review queue. Account matching uses registered sender-ID substrings and, where available, account-ending digits. A message with no explicit date can be suggested for review using its receive time as a starting value.

The duplicate fingerprint combines sender, direction, amount, day, and reference ID when present. It is a **heuristic**, so two genuine transactions may look alike. A message already in the review queue is not queued a second time. If it resembles an existing transaction, the review screen flags the possible duplicate and lets you decide whether to add it anyway.

The Home badge shows the number of pending messages. In the **Review queue**, open an item to inspect its original message and correct the account, direction, amount, date, category, or note. Tap **Add transaction** to save it, or **Not a transaction — dismiss** to discard it. The queue also supports selecting and dismissing several items. Its warning chips indicate missing details, a possible duplicate, or no suggested account.

An ignored message is not saved. A queued item temporarily contains the raw message so you can review it; accepting or dismissing deletes that queue row. By default, an accepted transaction stores extracted details but **not** the full message text. You can explicitly check **Keep the original message text with this transaction** during review if you want to retain it.

## Settings, privacy, and data safety

| Setting or permission | Behavior |
| --- | --- |
| `RECEIVE_SMS` | Requested when enabling automatic tracking; permits new SMS delivery to the receiver. To turn it off after granting, revoke SMS permission from Android's app settings. |
| `READ_SMS` | Requested separately when scanning the recent inbox. Scanning does not run in the background. |
| `POST_NOTIFICATIONS` | Requested on Android 13+ when you enable notifications. Without it, ledger and review functions still work. |
| App lock | Uses Android biometric or device PIN/pattern/password on foreground return. Requires an existing device screen lock. |
| Screenshot protection | Uses Android's secure-window flag to hide app contents in screenshots and the recent-apps view; enabled by default. |

The app declares no `INTERNET` permission and includes no account sync, bank integration, analytics, or ad service. Its Room database lives in Android's private app storage. App preferences contain UI/security flags and the last loan reminder day. `android:allowBackup="false"` disables Android's automatic backup for the app. The database itself has **no app-level at-rest encryption**; app lock controls access through the UI, while the Android app sandbox and device lock provide the underlying storage protection.

### Backup and restore

**Settings → Save encrypted** creates a password-protected backup using PBKDF2-HMAC-SHA256 and AES-GCM. The password must have at least eight characters and cannot be recovered. **Save plain JSON** remains available for users who need a readable file; keep it private. Backups include accounts, SMS sender identifiers, transactions, loans, transfers, repayments, budgets, recurring schedules, reconciliation records, and category rules. They omit pending SMS review items. They may include original SMS text for transactions where you explicitly chose to retain it.

**Settings → Restore** opens a file picker. Encrypted files prompt for the password first. The app then checks the file format and record references before showing its date and counts for confirmation. Confirming replaces the current ledger, finance tools data, and review queue in one database transaction: if it fails, the previous database contents remain. Older plain JSON backups are still readable. Keep an extra copy of any backup you rely on.

**Export CSV** saves ordinary transactions and transfers for spreadsheet use. Home exports the current filter; Settings exports all records. CSV excludes raw SMS bodies and pending review items and escapes spreadsheet formula-like text. CSV cannot be restored into the app.

**Erase all app data** removes accounts, transactions, loans, and review items from the local database and recreates the built-in Cash source. It is irreversible without a previously saved backup.

## How the application works internally

```text
Compose screens → ViewModels / StateFlow → FinanceRepository → Room DAOs → private SQLite database
                                      ↑
        SMS receiver / inbox scan / paste → SMS parser → account match + duplicate check
                                      ↓
                           transaction or review queue
```

- **UI and navigation:** `MainActivity` hosts Jetpack Compose and a Navigation Compose graph. The bottom tabs are Home, Accounts, Insights, Lending, and Settings. Detail, edit, paste, and review screens are additional destinations. ViewModels expose observable state, and Room-backed `Flow`s update screens after writes.
- **Application setup:** `FinanceApp` constructs a small `AppContainer`, creates notification channels, and schedules the loan check. `AppContainer` supplies the database, repository, and preferences without a dependency injection framework.
- **Persistence:** Room database schema version 5 contains the original account, SMS, transaction, and loan tables plus transfers, loan repayments, budgets, recurring templates, reconciliation snapshots, and category rules. A Cash account is seeded on first creation. Migrations cover older schema versions. Linked rows use foreign keys with cascade deletion.
- **Repository rules:** `FinanceRepository` is the main gateway for database operations. It validates positive finite transaction/loan amounts, checks that a selected account exists, handles account matching and SMS ingestion, and performs backup/restore.
- **Dates and money:** Stored dates are epoch-millisecond values. Date helpers define calendar periods and due-day comparisons. Amounts are stored as positive `Double` values with a separate income/expense type; display formatting rounds to two decimal places. This is a personal ledger, not an accounting-grade decimal engine.
- **Notifications:** Review and loan reminders use Android notification channels and open the relevant screen. Review notifications contain counts, not SMS bodies. Loan notification details are hidden when app lock is enabled.

### Key source files

| Purpose | Location |
| --- | --- |
| Entry point and wiring | `app/src/main/java/com/example/myfinancetracker/{MainActivity,FinanceApp,AppContainer}.kt` |
| Navigation and screens | `app/src/main/java/com/example/myfinancetracker/ui/` |
| Database schema and migrations | `app/src/main/java/com/example/myfinancetracker/data/db/AppDatabase.kt` |
| Business operations | `app/src/main/java/com/example/myfinancetracker/data/repository/FinanceRepository.kt` |
| SMS parsing and ingestion support | `app/src/main/java/com/example/myfinancetracker/sms/` |
| Balances and formatting | `app/src/main/java/com/example/myfinancetracker/util/` |
| Loan reminders | `app/src/main/java/com/example/myfinancetracker/reminders/` |
| Backup format | `app/src/main/java/com/example/myfinancetracker/data/backup/BackupCodec.kt` |
| App lock | `app/src/main/java/com/example/myfinancetracker/security/` |
| Tests | `app/src/test/` and `app/src/androidTest/` |

## Practical limits

- The app tracks **one displayed `Rs` currency**. It reads several currency prefixes in bank SMS but does not convert between currencies.
- Balances and charts reflect only recorded entries. Reconciliation compares the ledger with a statement balance you enter; there is no automatic bank feed or live balance lookup.
- SMS parsing and duplicate detection depend on message wording and are fallible. Review suspicious entries and use manual entry when needed.
- Voice input depends on the phone's speech recognizer. Recognized values are always presented for confirmation in the manual form.
- Lending records are separate from account transactions; settling one does not automatically create a payment entry.
- Plain JSON and CSV exports are unencrypted; use the encrypted backup option when confidentiality matters. Pending SMS review items are not included in backups.
