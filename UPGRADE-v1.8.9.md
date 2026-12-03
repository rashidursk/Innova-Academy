# v1.8.9 resource hardening
- Bound JSON API responses to 8 MiB; oversized responses fail instead of unbounded allocation.
- Use power-of-two image sampling and validate dimensions for local and remote previews.
- Handle unavailable document streams with a descriptive error.
- No SQL, signing or package changes. Existing overview migrations remain required.
- Static source checks only; Android build, live RLS tests, session revocation and battery profiling remain pending.
- Existing client-side analytics limits remain; do not use them as complete financial reports.
