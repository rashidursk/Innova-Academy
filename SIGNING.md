# Permanent APK signing

The existing debug build is retained for compatibility and re-signed by apksigner. This is not a production release build. Only the signed APK is uploaded. Missing secrets or a certificate mismatch fail the workflow.

Create a private key once, outside the repository, or reuse the original key if available. Keep an encrypted offline backup. Never commit the key or passwords.

```sh
keytool -genkeypair -keystore ~/innova-signing.p12 -storetype PKCS12 -alias innova -keyalg RSA -keysize 3072 -validity 10000
keytool -list -v -keystore ~/innova-signing.p12 -alias innova
```

Set repository Settings > Secrets and variables > Actions > New repository secret:
- ANDROID_KEYSTORE_BASE64: base64 -w 0 ~/innova-signing.p12
- ANDROID_KEYSTORE_PASSWORD: chosen password
- ANDROID_KEY_ALIAS: innova
- ANDROID_KEY_PASSWORD: same password for PKCS12
- ANDROID_CERT_SHA256: SHA256 fingerprint from keytool

If the installed APK was signed with a different key, Android will reject an in-place update. Back up local data before uninstalling; use the old signing key if available. Future versions must retain the same key and increase versionCode.
