# v2.7.0 — Personal profile cumulative release candidate
- Includes v2.6.1–2.6.9 source features unchanged. Version code 165.
- Apply INNOVA-v2.7.0-pending-migration.sql once after backing up the database; assumes v2.6.1 and earlier migrations were applied.
- Read-only profile audit included. Both buckets must be private; both personal tables must have RLS and no direct anon/authenticated SELECT; anon RPC false, authenticated RPC true. RPC checks admin internally.
- Existing permanent signing secrets and certificate verification retained. CI runs assembleDebug, lintDebug and testDebugUnitTest.
- Test admin profile editing, photo crop/replace/remove, document upload/preview/delete, PDF export and non-admin denial on real devices. Verify prior data and signed update.
- Android SDK/Gradle and live database not available locally; compile, signing and runtime tests pending. Document metadata still fetched in full; no malware scanner or automatic document deletion on profile removal.
