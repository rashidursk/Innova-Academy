# 3.7.0 release candidate
Debug workflow remains available for in-place testing. Signed Release APK is manual and requires repository Actions secrets MR_KEYSTORE_BASE64, MR_KEYSTORE_PASSWORD, MR_KEY_ALIAS, MR_KEY_PASSWORD. Never commit keys. Use the same release key for every update. A different signing certificate requires backup and uninstall before installing; test restore first, including separate vault backup. Verify certificate fingerprint against your own key. No key included.

Changes: restricted FileProvider to camera and share cache, existing documents remain in place; share copies older than 24h cleaned on startup. Large shares require extra free storage. Debug artifact name corrected. No schema change. No new fonts or translations in this candidate.

Before signing: build debug; test camera, share/open attachments and documents, scanner crop/zoom, notes delete/restore, vault import/export, encrypted vault backup/restore, workspace backup/restore, all themes and languages, Android 16/17. Verify large scans and low-memory behavior. Full security/runtime audit not completed. Do not treat this as production certification.

## 3.7.8 static release review
- FileProvider is non-exported and limited to shared/ and camera/ cache. Android automatic backup disabled.
- Vault uses AES-GCM; password backup code uses PBKDF2. No cryptographic penetration test performed.
- Workspace restore validates ZIP entry names, duplicates and size limits; database transaction present. Preferences commit after database transaction, so partial metadata restore on failure remains possible. Workspace ZIP is not inherently encrypted. Store it securely.
- Release workflow now runs lintRelease, verifies APK signature and exports SHA256 checksum. Lint may reveal outstanding issues and block release; do not bypass blindly.
- Debug and release artifact names updated; debug workflow read-only permissions. No application Kotlin, schema or encryption changes.
- Required device tests: upgrade from 3.7.7, note create/delete/restore, multi-page capture/reorder/crop, large PDF, vault import/export and separate encrypted backup restore, workspace backup restore, language/theme, permissions denied, rotation and low storage.
- Verify debug build before signing. Test restoring backups on a separate device before uninstalling any debug installation. No APK built or signed in this review.

## 4.0.0 release preparation
Version 84; application ID unchanged. No runtime source changes. Create a private permanent keystore locally (or reuse the existing release key), configure the four Actions secrets, then manually run Signed Release APK. Keep a separate encrypted backup of the key and passwords. Verify the APK certificate SHA-256 against the local key. Do not uninstall a debug installation until all backups have been independently restored successfully. Release lint, build, signing and device testing remain pending.
