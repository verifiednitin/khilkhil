# Android Release Keystore Backup Guide

Your app (`com.nitinindore99.balram`) must always be signed with the **same release keystore** so future updates (`v2.0`, `v2.1`, etc.) install seamlessly on top of older versions without losing saved parent settings or custom questions.

## Never Commit Secrets to Git
Keep these files strictly **out of Git/GitHub** (already listed in `.gitignore`):
- `keystore.properties`
- `*.jks` / `*.keystore`
- `local.properties`

## How to Back Up Safely
1. Locate your signing keystore referenced by `keystore.properties` (on your build machine).
2. Store an **encrypted backup copy** of BOTH:
   - the `.jks` / `.keystore` file, AND
   - the keystore password, key alias, and key password (e.g., inside a password manager such as Bitwarden / 1Password / Google Password Manager + an offline encrypted USB drive).
3. Record the certificate fingerprints once for verification:
   ```bash
   keytool -list -v -keystore <your-release.jks> -alias <your-alias>
   ```
   Verify that every released APK has matching **SHA-256** (`91:2C:41:AE:...`) before distributing.
4. For automated GitHub Releases later, store the Base64 keystore and passwords in **GitHub Repository Secrets**, never inside source files or YAML scripts.
