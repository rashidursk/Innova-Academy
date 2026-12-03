# INNOVA ACADEMY v2.2.0 release candidate

Baseline: v2.1.6 source; database baseline v1.9.0 (previous migrations must already be installed). No new application features. Version code 115. Existing package and signing fingerprint check retained. CI now rejects missing/invalid publishable key before compilation. Combined v2.1.5 migration statements retained in one transaction, so a SQL error rolls back the upgrade. Not a fresh-install schema. Do not run schema.sql on the live database. Back up first; use a staging database if available.

## Release gates (all pending until tested)
- [ ] GitHub Actions assembleDebug, lintDebug and signing fingerprint pass.
- [ ] Install over existing APK without uninstalling; verify login and existing records.
- [ ] Backup database and private storage; test combined SQL on staging; apply once to live after successful build and before using new app.
- [ ] Run security_audit.sql; verify RLS, private buckets, anon RPC denial and service-only account commit. Confirm deployed academy-provision validates bearer token and active admin.
- [ ] Admin: admission, accounts, batches, promotion, fees, receipts, reports, notices, ID cards.
- [ ] Teacher: assigned batches only, attendance, homework attachments and grading, exams and results.
- [ ] Student: own data only, homework deadline, MCQ timer, result and private downloads.
- [ ] Guardian: linked children only, fees, attendance, results and child selection.
- [ ] Negative tests: unrelated student/guardian/teacher, expired token, inactive account, anonymous storage and RPC.
- [ ] Network loss, background/resume, password change, logout, cache isolation, PDF/image preview, Bengali/English and dark mode.
- [ ] Measure startup, RAM and battery on device; record build logs and regressions.

Build uses permanently re-signed debug APK as in prior versions; not a Play Store release build. No Android SDK/Gradle available in authoring environment. No live database or device tests performed. Firebase push and full academic session isolation remain incomplete.
