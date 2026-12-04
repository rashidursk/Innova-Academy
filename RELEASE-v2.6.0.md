# v2.6.0 Release Candidate
Cumulative v2.5.9 baseline. CI now runs unit-test task and retains test results alongside lint reports. No new test cases are claimed. No application logic, database migrations or signing credentials changed.

## Manual acceptance checklist (pending)
- Upgrade over existing signed APK without uninstalling; verify saved session and data.
- Cold launch, letter splash, restoring loader, login and logout.
- Dashboard, modules, profile, back navigation and scroll restoration in light/dark themes.
- Check Bengali text and small-screen clipping; verify date/time pickers.
- Student, teacher, guardian and admin account isolation using authorized test accounts.
- Attendance, homework, exams, MCQ, library uploads and fee receipts (A4/thermal) using test records.
- Compare startup time, memory and battery against previous build on same device.
- Finish pending provisioning permission audit before production sign-off.

Android build and device tests are not performed locally. No new SQL required for this release candidate.
