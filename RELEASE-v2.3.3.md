# 2.3.3 Network-aware dashboard
- Validated network status and automatic refresh on reconnect; pause dashboard polling offline.
- Retain encrypted 24-hour dashboard cache with account/host/role scope, show full last-sync date/time, mark stale data on failed refresh.
- Clear displayed dashboard and cache on HTTP 401/403. No automatic retry of writes added.
- No database changes. Offline cold-start authentication remains online-only.
- Test airplane mode during signed-in dashboard, reconnect, sign out, role switching, 401/403, and background/foreground behavior. Build and device tests pending.
