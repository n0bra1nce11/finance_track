# Autonomous implementation brief for Codex

This brief turns the eight proposed features in [APPLICATION_GUIDE.md](APPLICATION_GUIDE.md) into an executable sequence for this Android repository. It is a handoff for implementation, not a claim that the features already exist.

## Objective

Add, in order: account transfers, partial loan repayments, category budgets, recurring transaction drafts, balance reconciliation, encrypted backup files, CSV export, and merchant/category rules. Preserve the app's local-first design and existing user data. Each feature should be usable and independently verified before starting the next.

## Existing architecture to preserve

- Kotlin, Jetpack Compose, Material 3, Room, Navigation Compose, Coroutines/Flow, hand-wired `AppContainer`.
- `FinanceRepository` is the gateway for persistent operations. Screens use ViewModels and observable state.
- Room schema version 4 and explicit migrations are in `data/db/AppDatabase.kt`; exported schemas are in `app/schemas/`.
- Backups use `data/backup/BackupCodec.kt`. Format version 1 currently contains accounts, SMS identifiers, transactions, and loans. Restore replaces current data in one Room transaction and clears pending SMS review.
- Transactions are positive `Double` amounts with `INCOME`/`EXPENSE` direction. Account balances are computed in `util/AccountBalances.kt`. Home totals and Insights aggregate ordinary transactions. Loans are currently an independent ledger.
- No `INTERNET` permission or server integration. Keep SMS access opt-in, and keep manual/paste entry functional without SMS permissions.

## Autonomous work loop

For each phase below, Codex should:

1. Read the relevant entities, DAO, repository, ViewModel, screen, backup codec, and tests before editing. Record the current behavior and the data invariant the feature must preserve.
2. Make a small feature design within the phase: user flow, data model, migration, repository API, backup format change, error handling, and tests. Resolve routine choices from the project's patterns. Ask the user only when a product decision cannot be inferred and would change persisted financial meaning.
3. Add focused tests for calculations, validation, migrations, and backup round trips where applicable. Run the narrow tests before and after the implementation.
4. Implement the repository/data change, then UI and navigation. Do not save incomplete or guessed financial entries automatically.
5. Run `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` after each phase. Run relevant Android instrumented tests on an emulator/test device if one is available; do not run them on a device containing real app data.
6. Update `APPLICATION_GUIDE.md` and the README for the completed behavior. Review `git diff` for accidental changes and record any test that could not run.
7. Commit only that phase's files when commit access is available and the workspace is clean enough to isolate them. Never discard unrelated user changes. Proceed to the next phase once the phase's acceptance checks pass.

If a check fails, fix that phase before advancing. If a platform or dependency limitation blocks a feature, document the exact blocker and continue with independent phases; do not pretend a partial implementation is complete. At the end, provide a feature-by-feature completion table and the test evidence.

## Project-wide rules

- Keep all account movements local and explicit. Do not call a transfer income or expense merely to make account balances change.
- Preserve existing database rows through every migration. Add a migration test starting from schema 4 for each schema change, and retain previous migration tests.
- When a new persistent feature must survive restore, extend the backup codec and validate references and amounts before changing the database. Support importing older backups with sensible defaults. Do not silently lose new records on export/restore.
- Preserve the app's current behavior of omitting pending SMS review items from backups. Do not add their raw text to CSV export or notifications.
- Keep operations that write two or more related rows atomic with `RoomDatabase.withTransaction`.
- Keep archived accounts in history but out of new-entry pickers, consistent with current behavior.
- Use existing `Rs` formatting and single-currency semantics. Do not imply exchange conversion.
- For financial comparisons and new calculations, define a consistent two-decimal money policy. Consider integer minor units for new persistent money fields; if changing old `Double` fields, provide a lossless migration strategy and regression tests.
- Keep all automated suggestions reviewable. A scheduled draft or category rule must not silently create a real transaction from an unverified guess.
- Avoid adding network, analytics, account sign-in, or cloud sync.

## Phase 1 — Transfers between accounts

**User flow:** From Home, create a transfer with source account, destination account, positive amount, date, and optional note. Show the transfer as one logical item with a detail/edit/delete flow. Both account balances change. Home income, expense, net, and Insights exclude the transfer. Archived accounts remain visible for historical transfers, but cannot be chosen for a new transfer.

**Data and behavior:** Add a dedicated transfer entity linked to two account IDs, rather than two ordinary income/expense rows. Reject identical source/destination, missing accounts, non-finite or non-positive amount. Creation, update, and deletion must be atomic. Decide how opening-balance dates affect each side using the existing `AccountBalances` rule: only movements on or after an account's opening date change its displayed calculated balance. Include transfers in backup, restore, account deletion behavior, and per-account transaction history.

**Acceptance checks:** A transfer of `Rs 250` from Cash to Bank reduces Cash's calculated balance by 250 and increases Bank's by 250; combined income/expense/net remains unchanged. Editing, deleting, archiving, restoring, and deleting either linked account do not leave orphaned rows.

## Phase 2 — Partial loan repayments

**User flow:** Open a loan and add one or more repayments with amount, date, and optional note/account transaction link. Show original amount, total repaid, and remaining amount. Mark settled when fully repaid; allow reversal/correction of a repayment. Preserve the existing manual settled toggle only if its meaning stays clear alongside repayments.

**Data and behavior:** Introduce repayment rows linked to loans. Validate positive amount and prevent total repayments from exceeding the loan amount unless the product explicitly supports overpayment. Keep repayment writes and settlement status consistent in one transaction. Do not alter account balances merely because a repayment was recorded; any bank/cash movement requires an explicit linked ledger entry or transfer. Include repayments in backup/restore and migrate existing settled loans without inventing repayment history.

**Acceptance checks:** A `Rs 1,000` loan with repayments of 300 and 200 shows 500 remaining. Editing/deleting the second repayment recalculates the balance. Existing settled loans remain settled after migration and restore.

## Phase 3 — Monthly category budgets

**User flow:** In Insights, set a monthly expense limit per category and see spent amount, remaining amount, and percentage for the selected month. Provide a clear over-budget state. An optional local alert can be enabled per budget.

**Data and behavior:** Budgets are expense-only and use the same category matching as transaction aggregation. Define how custom categories, uncategorized entries, and month boundaries work. Editing a transaction or category must update the budget immediately through observable flows. Alerts should avoid repeated notifications for the same budget/month threshold. Back up budget definitions.

**Acceptance checks:** Food limit 1,000 with two Food expenses of 300 and 450 shows 750 spent and 250 remaining; a correction to 550 updates it to 850. Changing month changes the measured spend without changing the configured limit.

## Phase 4 — Recurring transaction drafts

**User flow:** Create a template for regular rent, salary, bills, or subscriptions, choosing account, direction, amount, category, note, frequency, and next date. On its due date, show a draft/reminder. The user can confirm, edit, skip, or stop it.

**Data and behavior:** A schedule produces a draft, never a ledger entry by itself. Ensure one draft per occurrence, including after process restart or missed days. Define monthly behavior for the 29th–31st and leap years. Confirmation creates one normal transaction and advances the schedule atomically. A skipped occurrence advances without adding a transaction. Back up templates and pending recurrence state, but do not mix them with raw-SMS review items.

**Acceptance checks:** Reopening the app twice on a due day produces only one draft. Confirming produces exactly one transaction. Skipping produces none. A monthly schedule on the 31st has a documented result in shorter months.

## Phase 5 — Balance reconciliation

**User flow:** On an account, enter a dated statement balance and compare it with the calculated ledger balance at that date. Show the difference, then let the user inspect candidate missing or duplicated entries. Offer an explicit adjustment transaction only after confirmation.

**Data and behavior:** Reconciliation records are snapshots, not replacements for the opening balance. Calculate as-of-date balance using the existing account balance rules and transfers. Treat dates before an opening-balance date as unavailable rather than inventing a balance. A proposed adjustment must show its effect before saving and be visibly labeled in history. Include reconciliation records in backup/restore.

**Acceptance checks:** If the ledger shows 900 and the statement says 1,000, the difference is +100. Viewing the comparison creates no transaction. Confirming an adjustment changes the calculated balance by exactly +100 and records why.

## Phase 6 — Encrypted backup files

**User flow:** Offer password-protected export and restore. Require password confirmation on export and password entry on restore. Keep a clearly labeled legacy plain-JSON option only if needed for interoperability.

**Data and behavior:** Encrypt the complete serialized backup using a maintained Android-compatible cryptographic implementation, authenticated encryption, a random salt and nonce, and a password-derived key with versioned parameters. Do not hard-code a key or store the backup password. Reject a wrong password or modified file before any database write. Preserve import of existing format-1 JSON backups. Keep encrypted-file metadata minimal and do not expose record details before successful decryption.

**Acceptance checks:** Correct password round-trips all supported entities. Wrong password, truncated file, and tampered ciphertext restore nothing. Older plain backups still import after their normal confirmation step.

## Phase 7 — CSV export

**User flow:** Export all transactions or the currently selected Home filter to a file selected with Android's document picker. Include date, account, direction, amount, category, note, source, counterparty, and reference as applicable. Make transfers identifiable without reporting them as income or expense.

**Data and behavior:** Define a stable column order, UTF-8 encoding, and CSV quoting. Protect spreadsheet users from formula injection in user-controlled text fields. Do not include original SMS bodies or pending review items. CSV is an export format, not a restore format.

**Acceptance checks:** Commas, quotes, newlines, Unicode, and formula-like notes produce safe, parseable rows. An account/period filter exports only matching records. Home totals agree with the exported ordinary transactions for the same filter.

## Phase 8 — Category rules

**User flow:** Create, edit, reorder, enable, and delete rules matching merchant/counterparty or sender text to a category. Show the proposed category on the SMS review form and allow correction.

**Data and behavior:** Rule matching must be deterministic, case-insensitive, and explicit about priority. Do not overwrite a category the user has already set. Keep existing SMS auto-add behavior safe: category rules may fill a category for an otherwise eligible transaction but must not raise parsing confidence or resolve an ambiguous account. Back up rules.

**Acceptance checks:** Two matching rules produce the category from the documented higher-priority rule. Disabling a rule stops future suggestions without rewriting past transactions. A corrected category on review wins over the suggestion.

## Final integration pass

- Verify one end-to-end path across transfers, budgets, reconciliation, CSV export, and backup/restore using the same sample ledger.
- Verify a loan with repayments survives backup/restore and remains separate from Home totals unless explicit account entries were made.
- Verify recurrence and category rules cannot silently create duplicate ledger entries.
- Run `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`; run applicable device tests on an emulator/test device.
- Update user documentation and report any incomplete feature or unrun verification plainly.

## Ready-to-use Codex instruction

Copy the following into a Codex task in this repository:

> Read `APPLICATION_GUIDE.md` and `CODEX_FEATURE_IMPLEMENTATION_BRIEF.md`. Implement all eight phases in the brief autonomously, in order, preserving existing data and local-only behavior. For each phase, inspect the affected code, add focused tests and migrations, implement the complete user flow, update backup/restore and documentation, run the specified checks, and review the diff before moving on. Resolve routine choices from the brief and existing code. If a decision changes the meaning of a stored financial record and the brief does not settle it, ask one specific question; continue independent work while waiting. Do not stop after scaffolding or a partial phase. At the end, report each completed feature, migrations, tests run, and any remaining limitation.
