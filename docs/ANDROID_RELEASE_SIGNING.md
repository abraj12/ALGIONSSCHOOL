# Android Release Signing & GitHub Release Guide

This guide explains how **ALGIONS SCHOOL** (`com.algions.schoolmanagement`) manages permanent Android release signing, GitHub Actions APK publishing, and Firebase certificate registration without storing keystores or passwords in Git.

---

## 1. Why One Permanent Keystore Matters

Android verifies that every APK update installed over an existing release has the **same signing certificate**.
If the release keystore (`algions-school-release.jks`) is lost or replaced:

- Existing teachers cannot update the app in place (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`).
- Everyone must uninstall the previous build and lose local encrypted session state/preferences before reinstalling.

> **Never commit `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `keystore.properties`, or passwords to Git.** Root `.gitignore` blocks all of them.

---

## 2. One-Time Release Keystore Generation (Interactive)

Run the following command once on the owner's workstation using Android Studio's bundled `keytool`. Because `-storepass` and `-keypass` are omitted intentionally, `keytool` prompts interactively without leaving passwords in shell history:

### Windows PowerShell

```powershell
New-Item -ItemType Directory -Path "$env:USERPROFILE\AndroidSigning" -Force | Out-Null
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v `
  -keystore "$env:USERPROFILE\AndroidSigning\algions-school-release.jks" `
  -storetype PKCS12 `
  -keyalg RSA `
  -keysize 4096 `
  -validity 10000 `
  -alias algions-release
```

### macOS / Linux

```bash
mkdir -p "$HOME/AndroidSigning"
keytool -genkeypair -v \
  -keystore "$HOME/AndroidSigning/algions-school-release.jks" \
  -storetype PKCS12 \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -alias algions-release
```

When prompted:
1. Choose a strong password (PKCS12 typically uses the same password for store and key; press Enter if prompted to reuse the keystore password, or record both if separate).
2. Enter your organization details (for example `CN=ALGIONS SCHOOL`, `OU=Engineering`, `O=Algions AI Labs Pvt Ltd`, `C=IN`).
3. Confirm with `yes`.

### Mandatory Backup

Immediately back up:
- `$HOME/AndroidSigning/algions-school-release.jks` (or `%USERPROFILE%\AndroidSigning\algions-school-release.jks`)
- Key alias (`algions-release`)
- Keystore password and key password

Keep **at least two encrypted offline backups** outside this repository (for example: password-manager secure attachment + encrypted offline USB drive).

---

## 3. Configure GitHub Actions Secrets

Go to **GitHub Repository -> Settings -> Secrets and variables -> Actions -> Repository secrets** and add all four secrets:

| Secret Name | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded contents of `algions-school-release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password entered during `keytool` generation |
| `ANDROID_KEY_ALIAS` | `algions-release` (exact alias used above) |
| `ANDROID_KEY_PASSWORD` | Key password for `algions-release` |

### Generate `ANDROID_KEYSTORE_BASE64` Without Temp Files

**Windows PowerShell** (copies cleanly to clipboard):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\AndroidSigning\algions-school-release.jks")) | Set-Clipboard
```

**macOS:**

```bash
base64 < "$HOME/AndroidSigning/algions-school-release.jks" | tr -d '\n' | pbcopy
```

**Linux:**

```bash
base64 -w 0 "$HOME/AndroidSigning/algions-school-release.jks"
```

---

## 4. Register Release SHA-1 & SHA-256 in Firebase Console

Print the **public** certificate fingerprints of your keystore:

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v `
  -keystore "$env:USERPROFILE\AndroidSigning\algions-school-release.jks" `
  -alias algions-release
```

Copy the `SHA1` and `SHA256` digests, then:
1. Open **Firebase Console -> Project Settings -> Your apps -> Android (`com.algions.schoolmanagement`)**.
2. Click **Add fingerprint** and paste both the **SHA-1** and **SHA-256** release fingerprints.
3. If your Google Cloud API key has Android app restrictions enabled, add package `com.algions.schoolmanagement` + the release **SHA-1** there too.
4. Keep `android/app/google-services.json` tracked in Git (only Firebase **Admin SDK** service account JSONs must stay secret).

---

## 5. Local Signed Release Build (Optional)

Release builds read signing credentials strictly from environment variables (`android/app/build.gradle.kts`). Running `assembleRelease` without all four variables—or pointing to a missing keystore file—fails immediately via `verifyReleaseSigning` rather than silently producing an unsigned APK.

Debug tasks (`assembleDebug`, `testDebugUnitTest`, `lintDebug`) continue working without any release secrets.

To build and verify a signed release APK locally in PowerShell:

```powershell
$env:ANDROID_KEYSTORE_PATH = "$env:USERPROFILE\AndroidSigning\algions-school-release.jks"
$env:ANDROID_KEYSTORE_PASSWORD = "<prompted-password>"
$env:ANDROID_KEY_ALIAS = "algions-release"
$env:ANDROID_KEY_PASSWORD = "<prompted-key-password>"

cd android
.\gradlew.bat clean testDebugUnitTest lintDebug assembleRelease --no-daemon

& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --verbose --print-certs `
  app\build\outputs\apk\release\app-release.apk
```

Expected signed output: `android/app/build/outputs/apk/release/app-release.apk` (points to `https://algions-school-backend.onrender.com/`).

---

## 6. Automated GitHub Release Workflow (Tagging & Versioning)

Workflow: [`.github/workflows/android-release.yml`](../.github/workflows/android-release.yml)

### For Every Release

1. Update `android/app/build.gradle.kts`:
   - Increment `versionCode` by `1` (must always increase strictly on every release: `1`, `2`, `3`, ...).
   - Set `versionName` to the exact SemVer string matching the tag without `v` (for example `versionName = "1.0.0"` for tag `v1.0.0`, or `"1.0.1"` for `v1.0.1`).
2. Commit and push to `main`:
   ```bash
   git add android/app/build.gradle.kts
   git commit -m "chore(android): bump version to 1.0.1"
   git push origin main
   ```
3. Create and push an annotated SemVer tag (`vX.Y.Z`, or `vX.Y.Z-rc.1` for prereleases):
   ```bash
   git tag -a v1.0.0 -m "Release ALGIONS SCHOOL v1.0.0"
   git push origin v1.0.0
   ```

The workflow will automatically:
1. Verify tag syntax (`^v[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$`), `versionName` match, `android/app/google-services.json`, and presence of all 4 secrets.
2. Decode `ANDROID_KEYSTORE_BASE64` only into ephemeral `$RUNNER_TEMP` (`chmod 600`) and clean it up in `if: always()`.
3. Run `./gradlew --no-daemon clean testDebugUnitTest lintDebug assembleRelease`.
4. Verify APK signature (`apksigner verify --verbose --print-certs`), badging metadata (`aapt2 dump badging`), and production `BuildConfig`.
5. Publish a public GitHub Release with `ALGIONS-SCHOOL-v<tag>.apk` and `ALGIONS-SCHOOL-v<tag>.apk.sha256` at:
   `https://github.com/abraj12/ALGIONSSCHOOL/releases/latest`

---

## 7. Troubleshooting

- **`Tag version ... does not match android/app/build.gradle.kts versionName`**: Ensure `versionName` in `android/app/build.gradle.kts` equals the tag minus the leading `v` (e.g., `1.0.0` for `v1.0.0`) before creating and pushing the tag.
- **`Missing required GitHub Actions secret(s)`**: Check exact secret names under GitHub Repository Settings -> Secrets and variables -> Actions.
- **Invalid keystore / tampering / wrong password on Linux CI**: Re-generate `ANDROID_KEYSTORE_BASE64` from the original binary `.jks` using `[Convert]::ToBase64String([IO.File]::ReadAllBytes(...))` (never base64-encode a text file or add quotes).
- **`App not installed as package conflicts with an existing package` on Android**: You previously installed a debug IDE build signed with `debug.keystore`. Uninstall the debug build once, then install the official signed APK; future tagged releases will update smoothly in place.
