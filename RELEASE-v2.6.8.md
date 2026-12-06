# v2.6.8 Privacy and Security
- Restrictive storage write policies validate active administrator and canonical object paths.
- Reassert private buckets and personal details table/RPC grants.
- Client document signature checks (not malware scanning).
- Reset profile state when identity or token changes; clear personal details when closed.
- Startup cleanup of abandoned private PDF previews and old profile camera captures.
- Existing explicit export remains outside app access controls. Screenshot behavior unchanged.
- Run pending migration only after v2.6.1 baseline; defer until final release if desired.
- Android compile and live Supabase role tests not performed. Test admin, inactive admin, student, teacher, guardian, anonymous before production.
