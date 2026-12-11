# TuitionDesk — Smart Tuition Manager

**Tagline:** Your Tuition, Organized.  
**Platform:** Native Android (Kotlin, Jetpack Compose, Material 3, Room SQLite)  
**Mode:** 100% Offline-First • Zero Mandatory Login • Indian Rupee (₹) Default

---

## Architecture Overview

TuitionDesk follows Clean MVVM architecture backed by a normalized local SQLite database via Room (`TuitionDeskDatabase`, schema v2):

- `app/src/main/java/com/example/data/entity/` — 11 normalized Room entities (`students`, `batches`, `student_batches`, `fee_invoices`, `payments`, `payment_allocations`, `class_sessions`, `attendance_records`, `expenses`, `app_settings`, `audit_logs`) with foreign keys, unique constraints, and indexes.
- `app/src/main/java/com/example/data/dao/` — Parameterized DAOs returning reactive `Flow<T>` streams.
- `app/src/main/java/com/example/data/repository/` — `TuitionRepository` enforcing atomic transactions (`withTransaction`), integer paise accounting (`₹500 = 50000 paise`), duplicate invoice/attendance prevention, explicit multi-invoice payment allocation, and audit-trailed payment reversals.
- `app/src/main/java/com/example/services/` —
  - `PdfReceiptService` (native Android `PdfDocument`, `FileProvider` sharing, `PrintManager` printing)
  - `ReportExportService` (CSV & multi-page PDF report generation)
  - `BackupRestoreService` (ZIP backups with `tuitiondesk.db`, `settings.json`, `metadata.json`, SHA-256 checksum, optional AES-256-GCM encryption, schema validation, and automatic pre-restore safety backup)
  - `ReminderService` (native Android offline notifications via `NotificationManager` & `AlarmManager`)
- `app/src/main/java/com/example/ui/` — Material 3 theme (`Outfit` & `Inter` bundled fonts), reusable Canvas charts, 5 primary bottom navigation tabs (`Home`, `Students`, `Fees`, `Attendance`, `More`), and all feature screens.

---

## Financial Accounting Guarantees

- All monetary values are stored as integer **paise** (`Long`) to prevent floating-point rounding drift.
- **Invoice Balance** = `final_payable_paise - SUM(non-reversed payment_allocations)`.
- **Student Outstanding** = `SUM(remaining balances across all unpaid/partial invoices)`.
- Changing a student's future monthly fee never mutates previously generated invoices.
- Payments are immutable; corrections use explicit reversal with a mandatory reason and audit log entry.

---

## Build & Testing Instructions

### Build Debug APK
```bash
./gradlew :app:assembleDebug
```

### Run Full Unit & Robolectric Test Suite
```bash
./gradlew :app:testDebugUnitTest
```

Tests in `TuitionDeskRobolectricTest.kt` verify:
- Student CRUD, archiving, and historical preservation
- Batch management & duplicate assignment prevention
- Monthly invoice generation & duplicate prevention
- Scenarios 1–7 (partial payment ₹300/₹500, completion ₹200 -> PAID, explicit oldest-invoice allocation leaving newer invoice UNPAID, future fee change ₹500 -> ₹600 preserving old invoices, close/reopen DB persistence, backup/wipe/restore with plain and AES-256 encrypted ZIPs, offline execution)
- Attendance creation, duplicate prevention, and percentage calculation
- PDF receipt generation & CSV report export
- SQLite `MIGRATION_1_2` schema upgrade with zero data loss
