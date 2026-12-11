# MoneyTrack v2 - personal money manager (Android)

Kotlin - Jetpack Compose (Material 3) - Room - WorkManager. Fully offline; data stays on the phone.

## Tabs
Trans. (daily list + calendar, month summary) | Stats (donut + trends, week/month/year) |
Budget (overall monthly budget + per-source limits) | Accounts (cash/bank/wallet balances) |
More (Sources, Recurring bills, Export CSV, Settings)

## Build
Android Studio: open folder, sync, Run.  Or push to GitHub: Actions builds the debug APK (see .github/workflows/build.yml).

## Architecture
UI (Compose) -> ViewModels -> Repository -> Room DAOs. Rules (alerts, recurring posting, account safety) live in data/Repository.kt.
DB is version 2; MIGRATION_1_2 keeps v1 data. Future changes: bump version + add a Migration, never destructive.

## Roadmap
Transfers between accounts - savings goals - biometric lock - Drive backup/restore - home-screen widget - daily "log your expenses" reminder
