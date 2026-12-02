# v1.6.8 — Stability and security
- Android 13+ recent-app snapshots disabled; normal screenshots remain available.
- Startup session uses conditional refresh-token rotation and clears rejected/inactive sessions.
- Session refresh retries back off from 30 to 240 seconds; no automatic write retries.
- API and document transfers disable HTTP caching; API read timeout 20 seconds, connect 15 seconds; document read 30 seconds.
- Academic, classroom, exam and routine operations guard against concurrent submissions within the open screen. Exam/routine propagate coroutine cancellation.
- Document downloads bounded to 10 MiB; safe network/HTTP messages in classroom and library.
- No SQL, signing or package changes. Not server-side idempotency; ambiguous writes must be checked before retry. Existing two-stage document upload can leave metadata if object upload fails.
- APK compilation and device tests pending. Test login, session expiry, logout, airplane mode, rapid taps, PDF upload/download, Android recents and role isolation.
