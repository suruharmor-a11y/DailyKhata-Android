# DailyKhata Android

Kotlin + Jetpack Compose + Room based Hindi-first personal ledger application.

## Current app modules

- Income and expense entries stored as integer paise in Room.
- Cash, UPI, Google Pay, PhonePe, Paytm, bank transfer and other payment modes.
- Party management and udhar given/taken records.
- Repayment create/edit/delete guarded by database transactions; overpayment is rejected.
- Dashboard totals for income, expense, cash balance, udhar receivable/payable and daily/monthly summaries.
- Party ledger with lifetime outstanding totals, custom date-filtered transaction preview and Android Share Sheet export.
- Daily, monthly and custom date-range reports with invalid/reversed date range validation.
- UPI notification review inbox with pending/history views, amount/party correction, income/expense classification and explicit confirmation before financial entry creation. Notification parsing remains heuristic; users must verify every suggestion.
- Encrypted backup/restore UI using Android file picker, AES-GCM, random salt/nonce and PBKDF2-HMAC-SHA256 (310,000 iterations) for new DKA2/DKA3 backups. Restore validates the snapshot and asks for confirmation before a transactional replacement.
- Settings screen with Notification Access status, backup access, data counts and Android app information.

## Database and data safety

- Room database schema version: 3.
- Explicit migrations: 1→2 and 2→3; no destructive migration is configured.
- Repayment mutations and backup restore run inside Room transactions.
- New backup exports use PBKDF2-HMAC-SHA256 and AES-GCM. DKA1 legacy transaction-only backups are supported for read-only compatibility; the legacy SHA-256 derivation is not used for new exports.
- Backup passphrases are user-managed. Keep them safe; they cannot be recovered by the app.
- UPI notification text is treated as an untrusted suggestion and is not posted to the ledger until the user reviews and confirms it.

## Build

Requirements:
- JDK 17
- Android SDK platform 35
- Android SDK Build Tools 35.0.0
- Gradle 8.7

Build a debug APK:

```bash
gradle wrapper --gradle-version 8.7 --distribution-type bin
./gradlew :app:assembleDebug
```

Run JVM unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

Run instrumentation tests on an Android 34 Google APIs x86_64 emulator:

```bash
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

## Migration and integrity tests

The Android instrumentation suite includes real Room `MigrationTestHelper` upgrades for 1→2, 2→3 and 1→3, plus repository tests for repayment overpayment, negative repayments, duplicate transaction fingerprints, transactional restore rollback and explicit UPI approval. Run them with `./gradlew :app:connectedDebugAndroidTest` on an Android emulator.

## Known verification gaps

- Room schema snapshots for database versions 1, 2 and 3 are stored under `app/schemas/com.dailykhata.app.KhataDatabase/`. Instrumentation migration tests create real historical SQLite databases, insert legacy rows, execute 1→2, 2→3 and 1→3 upgrades, then validate retained data, columns, indexes and foreign keys with `MigrationTestHelper`.
- Instrumentation tests currently cover critical UI smoke flows only; the emulator runner must pass independently before the Android UI test suite can be considered green.
- UPI notification parsing is heuristic and cannot guarantee correct payment direction or counterparty; manual correction and explicit confirmation are required.
- The debug APK is signed with the Android debug key and is intended for testing/sideload installation, not Play Store production distribution.
- No claim of physical-device installation verification is made by CI.

## Privacy and signing

Do not commit local.properties, credentials, signing keys, keystores or passwords. CI produces a debug-signed APK when no release signing key is configured.
