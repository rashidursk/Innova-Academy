# INNOVA ACADEMY v1.0.0
Foundation prototype. Demo dashboards are isolated from real data. Module cards are placeholders. Language toggle covers core navigation only. No persistent login or production signing yet. Never enter a service_role key. Use only the Supabase publishable or anon key. Configure Supabase: run schema.sql once, disable public signup, create users in Authentication and assign each user a profile via SQL editor. Enter project URL and public key in app. Login checks the server-assigned role using RLS. No real student records are stored yet. GitHub Actions builds a debug APK; debug signing may change across runners. Set up a persistent private release keystore before distributing updates. Build has not been executed in the authoring environment.

## v1.0.1
Login card, collapsible server settings, password visibility, theme selection, two-column role module dashboard and About dialog. Modules remain placeholders. Cloud credentials are entered under Server settings; sessions are not persisted. APK build not tested.

## v1.0.2
Run schema.sql in Supabase SQL Editor (also works as migration). Disable public signups. Create users via Authentication > Users, then assign profiles via SQL examples. Link guardians only after verifying both roles and consent. Save project URL and public anon/publishable key in app settings; never use service-role or secret keys. Password recovery requires a configured Supabase redirect/reset web page. Persistent authenticated session and in-app account administration are not implemented yet; configuration alone persists. Demo mode is separate. APK build not tested.

## v1.0.3
Run the appended schema.sql migration in Supabase before using Admissions or Students. Active administrators can create, list, search and edit admission records. Demo data is temporary and never sent to Supabase. Admission records are separate from authentication accounts. Photo upload, linked accounts, printable ID cards, pagination and managed class/batch selection are pending. No Android build or live Supabase integration test has been performed.

## v1.0.4
Run updated schema.sql in Supabase SQL editor. Admin Teachers and Guardians directories support create/edit/search/active status and guardian links to multiple admission records. These are administrative records, not Auth accounts; subject/batch are text fields. Guardian dashboard access and account provisioning remain pending. Demo records are temporary. No Android build or live database test performed.

## v1.0.5
Admin Classes, Subjects and Batches master screens. Apply schema.sql after backing up Supabase. Existing free-text admission and teacher fields are unchanged; relational allocation and capacity enforcement are pending. Demo records are temporary. APK and live database not tested.

## v1.0.6 attendance
Run updated schema.sql in Supabase SQL editor after backup. Admin must explicitly populate attendance_accounts, batch_students, batch_teachers and teacher_subjects using existing UUIDs in SQL editor. These mapping tables have no client grants; mapping UI and capacity enforcement are pending. Teacher attendance is restricted to assigned batches; student and guardian history uses explicit account links. Admin can mark any active batch. History is limited to 1000 rows. Monthly reports, percentages, push notifications and mapping UI are pending. No APK or live database test performed.

## v1.0.7
Weekly routine CRUD (no delete; cancel instead), admin-only writes, role-filtered reads, today filter, server-side teacher/batch overlap check. Run updated schema.sql. Existing account and batch links are required. Cancellation and rescheduling affect the recurring weekly slot, not a single date. Teacher-subject mapping enforcement, dated exceptions and notifications are not included. Build and live database tests pending.

## v1.0.8 Fees
Apply the appended v1.0.8 SQL in Supabase SQL Editor after backing up the database. Admin creates charges manually and records cash/UPI/bank payments; linked student/guardian accounts can read their ledger. Payment retries reuse a UUID while the panel remains open. Do not retry an uncertain payment after reopening without checking history. No live payment gateway, PDF export, automatic billing or refund workflow yet. Build and live database testing pending.

## v1.0.9
Text homework and subject notes, batch-scoped publishing, student text submissions until the deadline (India date), staff feedback, guardian read-only monitoring. Apply the appended v1.0.9 SQL section to an existing v1.0.8 database after backup. Existing account and batch mappings are required. PDF upload, private file storage, numeric grading and notifications are not implemented. Build and live backend tests remain pending. Test cross-batch and unrelated guardian access before production use.

## v1.1.0 stability candidate
Back navigation and exit confirmation, explicit own-profile lookup, public-key-only validation (legacy anon JWT or publishable key), HTTPS Supabase host restriction, version consistency and CI lint reports. No schema changes. Existing modules retained. Android SDK/Gradle unavailable in authoring environment; compilation, lint and live RLS tests must be run externally. Do not use real student data until role isolation is verified. Account linking, token refresh, persistent signing and production deployment remain pending.

### First build checklist
1. Push the extracted project including .github to a private GitHub repository. Run Android APK workflow.
2. Install debug APK; test all four demo dashboards, back and exit, rotation and network failure.
3. Create a separate test Supabase project; run schema.sql and follow account mapping instructions above. Use only a publishable or anon key.
4. Verify admin CRUD, assigned teacher attendance, routine, fees and homework; verify unrelated student/guardian and disabled accounts cannot read or write records. Test expired tokens and duplicate payments.
5. Do not publish debug APK. Preserve a stable signing key before distributing updates.

## v1.1.1 Build Fix
Use the hosted runner SDK manager directly; install only required SDK packages. No schema changes. APK compilation not verified locally.

## v1.1.2
UI refresh: green palette, separate module views, bottom navigation, illustrative demo statistics, profile settings, system bar contrast, vector launcher icon and data extraction exclusions. Account linking UI and animated splash deferred. No database migration. Build and runtime testing required.
