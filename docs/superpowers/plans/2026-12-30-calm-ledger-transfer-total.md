# Calm Ledger, Transfers, and Account Total Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give Home a calm ledger layout, make self bank transfers a first-class flow, and show an honest active account total.

**Architecture:** Preserve the existing transfer entity and balance calculation. Add pure presentation calculations for mixed activity and the known balance total, then wire dedicated transfer entry and detail UI through navigation. Update the Material 3 theme without changing the database schema.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Room, Navigation Compose, JUnit, Gradle.

**Spec:** `docs/superpowers/specs/2026-12-30-calm-ledger-transfer-total-design.md`

## Global Constraints

- Transfers never enter income, expense, or net recorded totals.
- Only active accounts with known calculated balances contribute to the account total.
- Preserve light/dark support, five tabs, voice, SMS review, CSV export, and recurring drafts.
- No Room schema or backup format change.

## Review Focus

- No active accounts: total unavailable, never a false zero.
- Unknown balance with recorded movement: total excludes that movement.
- Archived account: excluded from total but still visible.
- Archived transfer endpoint: existing selection can remain, new selection must be active.
- Same-day transaction and transfer: stable chronological Home order.

---

### Task 1: Account total model and UI

**Files:** Create `util/AccountTotals.kt`; modify `ui/accounts/AccountsViewModel.kt`, `AccountsScreen.kt`; test `app/src/test/java/com/example/myfinancetracker/util/AccountTotalsTest.kt`.

**Interfaces:** `AccountTotals.compute(accounts: List<AccountEntity>, balances: Map<Long, AccountBalance>): AccountTotal` produces `knownTotal: Double?` and `missingCount: Int`.

- [ ] Write tests for known, unknown, archived, and no-active balances.
- [ ] Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew testDebugUnitTest --offline`; expect the new test to fail.
- [ ] Implement model, total card, missing balance edit action, and active/archived grouping.
- [ ] Run the unit tests; expect pass.
- [ ] Commit.

### Task 2: Transfer entry, edit, and detail

**Files:** Create `ui/transfers/TransferScreen.kt`, `TransferViewModel.kt`; modify `ui/navigation/Destinations.kt`, `FinanceNavHost.kt`.

**Interfaces:** `Destinations.transferEntry(id: Long = -1L)` and `Destinations.transferDetail(id: Long)`; screens use existing repository transfer operations.

- [ ] Write focused tests for endpoint and amount validation.
- [ ] Run unit tests; expect failure.
- [ ] Implement form, detail/edit/delete flow, and navigation.
- [ ] Run unit tests and `compileDebugKotlin --offline`; expect pass.
- [ ] Commit.

### Task 3: Home activity and add flow

**Files:** Create `ui/dashboard/ActivityItem.kt`; modify `ui/dashboard/DashboardScreen.kt`, `ui/components/CommonComponents.kt`, `ui/navigation/*`, `ui/transactions/ManualEntryScreen.kt`; add activity tests.

**Interfaces:** `ActivityItem.merge(transactions, transfers)` returns date-sorted activity. Add sheet launches Expense, Income, Self bank transfer, Voice entry. Manual entry accepts a preset `TransactionType`.

- [ ] Write mixed-order and transfer-exclusion tests.
- [ ] Run unit tests; expect failure.
- [ ] Implement Home activity, compact toolbar, one Add action, and type preset.
- [ ] Run unit tests and compile; expect pass.
- [ ] Commit.

### Task 4: Calm ledger styling and verification

**Files:** Modify `ui/theme/Color.kt`, `Theme.kt`, `Type.kt`, plus Home/Accounts refinements.

**Interfaces:** Material theme tokens for light and dark screens; dynamic color stays optional.

- [ ] Implement off-white/deep green palette and legible dark counterpart.
- [ ] Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --offline`; expect pass.
- [ ] Inspect a compact layout if an emulator is available; record limitation otherwise.
- [ ] Commit.
