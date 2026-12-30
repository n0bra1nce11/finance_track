# Calm ledger UI, self bank transfer, and account total

## Intent

Give My Finance Tracker the calm ledger appearance proposed in the conversation, make transfers between the user's own accounts easy to enter, and show a combined balance in Accounts. The design must keep recorded income/expense separate from account-to-account movement and must not claim an unknown balance is zero or a live bank balance.

## Current state

- The app uses Compose Material 3, five bottom tabs, a green fallback theme, and Android dynamic color by default on supported devices.
- Home has one summary card, period/account/type filters, a card for every transaction, a separate transfer section, two floating action buttons, and several top-bar icons.
- Transfers already have their own Room entity and repository operation. They affect source and destination account balances but do not enter Home income/expense totals. Creating and editing them currently requires Settings → Finance tools → Transfers.
- Accounts computes a nullable calculated balance for each account. If there is no opening balance, it displays recorded net movement with an explanation. There is no combined total.

## Goals

1. Make the key numbers and recent activity readable at a glance on a compact phone.
2. Make **Self bank transfer** available from Home's main Add action, using the existing transfer entity and validation.
3. Show a total for active bank accounts and Cash without mixing known balances with estimated recorded movement.
4. Preserve every existing action, light/dark support, SMS review, voice entry, exports, and accessibility.

## Non-goals

- No bank connection, live balance, currency conversion, or new transaction category stored as an income/expense row.
- No change to the account balance formula or transfer persistence schema.
- No redesign of every Settings and Finance tools form in this pass.

## Approaches

### Self bank transfer

1. **Use the existing transfer record (chosen):** a dedicated source, destination, amount, date, and note flow. Both balances change; income and expense do not. This needs UI/navigation work but no data migration.
2. Add a `Self bank transfer` category to ordinary transactions: simple UI work, but the entry would still be income or expense and distort totals.
3. Create paired expense and income entries: balances move, but both sides inflate the ledger totals and can get out of sync when edited.

### Combined Accounts total

1. **Sum known calculated balances (proposed):** include active banks and Cash that have opening balances. If any active account has no opening balance, label the sum **Known balance total — incomplete** and show how many accounts are missing. If none are known, show **Total unavailable**. This avoids inventing a balance.
2. Use recorded net movement as a proxy for missing balances: gives a number immediately but can substantially misstate money held.
3. Hide the total until every account has an opening balance: accurate, but gives no partial value to users setting up several accounts.

Archived accounts are excluded from the headline total and remain visible below with their history intact. The total card says **Active banks + Cash**. This is a proposed product choice the user can correct before implementation.

### Visual direction

Use the previously accepted **calm ledger** style. Keep Material 3 components and the existing five destinations while giving them a consistent off-white and deep green palette. Support an equivalent dark palette. Income and expense use muted green/red with a text sign and label, never color alone. Keep readable contrast, system font scaling, and touch targets of at least 48 dp.

## Home experience

```text
My Finance Tracker                   Search  More

This month
Net recorded                    Rs 24,500.00
Income  +Rs 68,000       Expense  −Rs 43,500
Calculated from recorded transactions

[This month] [All accounts] [All types]

Recent activity
Groceries · Cash · Today             −Rs 1,250
Self bank transfer · Bank → Cash     Rs 3,000
Salary · Bank · Yesterday           +Rs 60,000

                                    [ + Add ]
```

- The net recorded amount is the hierarchy anchor for the selected period/filter. It is never described as money currently in the bank.
- Transactions and transfers appear in one date-sorted activity list. Transfers carry a neutral **Self bank transfer** label and show both account names. Their amount has no income/expense sign.
- Replace the pair of floating buttons with one **Add** action. Its sheet offers **Expense**, **Income**, **Self bank transfer**, and **Voice entry**. The transaction form opens with the chosen type preselected. Voice continues to open the form for confirmation.
- Keep search, CSV export, pending SMS review, and recurring-draft access. Place less frequent actions in an overflow menu or secondary row so the toolbar remains usable on a small phone.
- Use one prominent summary surface and lighter, divided activity rows instead of a card around every transaction. Preserve clear selection and screen-reader labels.

## Transfer experience

- The Add sheet opens a dedicated transfer form. It has source and destination pickers, amount, date, and optional note. Only active accounts can be chosen for new transfers; Cash is eligible.
- Reject identical accounts, a missing account, and a nonpositive or nonfinite amount. Show validation near the form and keep entered values on failure.
- Opening a transfer in Home shows its details and Edit/Delete actions. Deleting asks for confirmation. Editing an old transfer may retain an archived source/destination, but a new selection must be active.
- The existing transfer records, backup format, and account-balance calculations remain the source of truth. No pair of synthetic income/expense transactions is created.

## Accounts experience

```text
Accounts

Known balance total              Rs 1,42,500.00
Active banks + Cash · Incomplete
1 account needs an opening balance

Cash                            Rs 12,500.00
Everyday Bank                  Rs 1,30,000.00
Savings Bank                  Balance unknown

Archived accounts
Old Bank                       History retained
```

- A total card appears above the account list and updates from the same Room flows as individual account balances.
- Only `AccountBalance.balance` values contribute to the sum. `recordedNet` is never treated as a current balance. Show missing-account count and an entry point to edit those accounts.
- If all active accounts have known balances, label the figure **Total across active accounts**. If some are unknown, label it **Known balance total** with **Incomplete**. If none are known, display **Total unavailable** instead of `Rs 0`.
- Archived accounts remain available for historical inspection and are visually separated from active accounts; they are excluded from the headline total.

## Implementation boundaries

- `ui/theme/Color.kt`, `Theme.kt`, and typography: coherent light/dark tokens; avoid hard-coded screen colors.
- `ui/components/CommonComponents.kt` and `ui/dashboard/*`: summary hierarchy, activity rows, one Add action, mixed chronological list, and compact toolbar.
- `ui/navigation/*` plus a focused transfer screen/ViewModel: Add sheet destinations and transfer detail/edit flow.
- `ui/accounts/AccountsViewModel.kt`, `AccountsScreen.kt`, and a small pure calculation helper: combined total and incomplete state.
- Existing repository transfer methods and database remain unchanged unless a UI validation gap requires a narrow fix.
- Tests for total semantics, transfer exclusion from income/expense totals, and Home filter ordering. Compose/UI checks on a compact device or emulator where available.

## Acceptance criteria

1. Creating a `Rs 250` transfer from Bank A to Bank B decreases A by 250, increases B by 250, and leaves income, expense, and net unchanged.
2. A transfer is visible in date order on Home, can be opened, edited, and deleted, and remains backed up through the existing transfer backup.
3. Two known active balances of 1,000 and 500 produce a total of 1,500. A third active account with no opening balance marks it incomplete without adding its recorded net movement. Archiving a known account removes it from the active total.
4. Home's Add action reaches expense, income, transfer, and voice entry; search, review queue, recurring badge, CSV export, and all five tabs remain reachable.
5. Light and dark layouts remain readable with larger system text, accessible contrast, and sufficient touch areas.

## Open decision

The account total treatment for missing opening balances is proposed as **known balances only, clearly incomplete**. Change this if the user chooses a different interpretation before implementation.
