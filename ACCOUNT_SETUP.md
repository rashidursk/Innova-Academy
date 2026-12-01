# INNOVA ACADEMY v1.3.4 — Account & Academy Management

## Before deployment
- Use a separate test Supabase project first. Backup database and Auth configuration before applying SQL. Existing deployments must have all earlier migrations (including account_views_migration.sql); then run only academy_accounts_migration.sql. Fresh deployments use schema.sql (contains the new migration). Do not run destructive resets.
- Keep the existing APK signing keystore and all five GitHub Actions secrets. The existing workflow is unchanged except artifact filenames. Version code is 36. The APK is still a re-signed debug build, not a production release.
- Disable public signups in Supabase Auth. Configure a working custom SMTP provider for invitation/recovery emails; verify delivery and rate limits. Only use a publishable/anon key in the app. Do not put service-role keys in the APK or commit them.

## First administrator (once, owner only)
1. Supabase Dashboard > Authentication > Users: create your own user with a strong password and confirm its email. Copy its Auth UUID.
2. Open first_admin_setup.sql, replace `REPLACE_WITH_ADMIN_AUTH_UUID` with that UUID, and run the edited text in SQL Editor as the project owner. Do not run if an admin already exists. Existing admins are unchanged.
3. Save the Supabase project URL and publishable/anon key in the APK Server Setup. Sign in. Admin > All Modules > Academy Settings: edit name, address, phone and contact email. The header/logo remain INNOVA ACADEMY.

## Deploy secure account provisioning
From a computer with Supabase CLI installed and authenticated, in this source folder:

```sh
supabase login
supabase functions deploy academy-provision --project-ref YOUR_PROJECT_REF --no-verify-jwt
```

Alternatively, deploy the contents of `supabase/functions/academy-provision/index.ts` in the Dashboard Edge Functions editor and disable the legacy gateway JWT verification for this function only. This function independently requires a bearer token, verifies it using Supabase Auth getUser, checks the caller's active admin profile, and the database commit rechecks authorization. Do not remove these checks. Standard Supabase Edge Functions server environment variables SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are used; never pass a secret key to the APK. The function is not an anonymous signup endpoint.

## Configure email codes (required for in-app activation and reset)
Supabase Dashboard > Authentication > Email Templates. Change the **Invite user** and **Reset password** templates to send the one-time code instead of a link. Example body for either template (use a corresponding subject):

```html
<h2>INNOVA ACADEMY</h2>
<p>Your one-time verification code is: <strong>{{ .Token }}</strong></p>
<p>Enter this code only in the INNOVA ACADEMY app. Do not share it.</p>
```

Do not use a confirmation-link-only template with this version of the app. Configure expiry and rate limits in Supabase Auth; don't weaken them. Verify the invite and recovery codes on the test project. Official references: https://supabase.com/docs/guides/auth/auth-email-templates and https://supabase.com/docs/reference/swift/v3/auth-resetpasswordforemail .

## Create a student, teacher or guardian login
Create the corresponding directory record first. Admin > Accounts > Create Login Account: select role, select unlinked active directory record, enter verified recipient email, confirm invitation. The Edge Function sends an invite and writes profile and directory mapping in one database transaction. The recipient uses **Activate Account** with the invitation code and chooses a password (minimum 8 characters in the app, subject to server policy). They can then sign in. Existing manual UUID linking and allocations remain available. Batch assignment and guardian-to-child linking are separate existing steps. The old active/inactive controls still work.

Auth invitation and SQL linking are two separate services. If the response is uncertain or linking fails, an invitation may already have been sent. Do not blindly retry or delete users; inspect Authentication Users, profiles and attendance_accounts. Owner may reconcile an unlinked Auth identity using the existing manual linking panel after verifying the intended recipient; no automatic deletion or reassignment is done. No account is granted academy access without an active role profile. Confirm the directory record and email belong to the intended person.

## Password reset
Login > Forgot Password > enter email > Send Recovery Code > enter email code, new password and confirmation > Set Password. The app verifies the code with recovery type, updates the password with the short-lived recovery access token, then attempts global logout; the user signs in normally afterward. Recovery tokens/passwords are not stored in preferences. If the update fails after verification, retry the update while the dialog is open or request a new recovery code. Password reset requires the configured email templates and SMTP delivery; it does not work offline.

## Verification checklist (not yet executed against a live backend)
- Build signed APK, verify fingerprint and install over v1.3.1 without uninstalling.
- Fresh first admin setup, existing admin preservation, repeated bootstrap rejection.
- Academy settings read/write, denied writes by non-admin, denied inactive profile.
- Invite student/teacher/guardian; confirm profile and correct unique directory link, activate and sign in; verify email mismatch, invalid/duplicate record, existing email, mail failure, concurrent invites, and recovery from partial failure.
- Call function with no token, bad token, student/teacher/guardian and disabled admin; expect rejection; confirm client cannot call service-only commit RPC.
- Test valid, invalid, expired and reused email codes, password mismatch/policy rejection, successful password change, old password rejection and existing sessions.
- Regression-test all old modules, demo mode, theme/language, session restoration, no database loss and no signing key changes. Do not use real student data before RLS/security tests pass.

## Remaining limitations
No logo upload, dynamic header branding, full translation of new fields, production SMTP deployment, automatic token refresh during active session, full RLS audit or live tests. Existing app session logic stays intact. First admin is intentionally owner-only rather than public in-app signup. APK compilation and live SQL/Edge Function tests were not available in the authoring environment.
