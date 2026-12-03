# Performance maintenance v2.1.6
- Homework PDF preview retains one downloaded PDF while open, clears on close; page rendering remains on IO.
- Routine clock runs only while resumed.
- Dashboard encrypted cache reads and writes move to IO dispatcher.
- ID photo decoding uses bounded power-of-two sampling (900 pixels).
- No SQL changes; retain v2.1.5 combined migration and audit.
- Verify PDF page navigation, closing/reopening, routine background/resume, dashboard cache, large ID photos, and signed APK build. No device benchmarks or compilation performed.
