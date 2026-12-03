# v1.9.6
- Startup cleanup of expired app-owned study share, camera and preview files on a worker thread. Share files expire after one hour; camera/preview files after 24 hours.
- Recheck token expiry after bounded delays rather than refreshing early for long-lived tokens. Existing refresh backoff retained.
- Sanitized login network error messages.
- No SQL or signing changes. Compilation and device tests pending.
