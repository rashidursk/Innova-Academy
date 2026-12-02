# v1.5.7 — Notice Board
- Notice counts, search, All/Unread/Urgent/Read/History filters, urgent cards, IST timestamps.
- Staff composer, input limits, publish and archive confirmation.
- Refresh on entering/resuming the board and every 60 seconds while it is open and foregrounded; manual refresh and stale-data warning.
- Existing RPCs and access rules unchanged. Requires previously installed notice_migration.sql (or equivalent schema). No new migration or secret.
- Server returns at most 200 notices. Counts and search apply to loaded records. No push notifications, background polling or OS notification permission added.
- Android build and live role-based tests pending. Test publish, read, archive, search, urgent filters, refresh and denied cross-batch access with test accounts.
