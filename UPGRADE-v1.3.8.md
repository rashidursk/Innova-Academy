# v1.3.8 — Foreground dashboard synchronization
- Refresh immediately on dashboard entry or activity resume, then every 60 seconds while resumed. Retry failed reads after 30 seconds.
- Manual refresh and last successful sync time; stale data warning on failed reads.
- No background polling, automatic write retries, offline write queue or database changes. Existing dashboard migration is required.
- Existing module workflows and signing preserved. Android compilation and live testing pending.
