# v1.9.0 Release Candidate

- Version code 88; existing application ID and signing secrets retained.
- Corrected stale v1.4.5 signed APK and artifact names in GitHub Actions.
- Combined the three overview migrations into one transaction; requires existing v1.7.8 database and prior migrations. Do not rerun schema.sql.
- Back up database, apply combined_overview_migration.sql, then build and run lint via GitHub Actions.
- Run security_audit.sql separately for read-only inspection.
- Test all four roles, unauthorized cross-account access, fees and attendance totals, document upload and preview, offline cache and logout. Analytics limits from prior versions remain. Firebase push is not implemented.
- No Android compilation, live SQL execution or device tests performed in this environment.
