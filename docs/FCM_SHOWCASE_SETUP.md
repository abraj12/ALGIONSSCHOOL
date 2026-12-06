# FCM Push Notification Showcase Setup Guide (ALGIONS SCHOOL)

This guide explains how to configure real Firebase Cloud Messaging (FCM) push delivery for the **ALGIONS SCHOOL** showcase using your own Firebase project, **Render** (`algions-school-backend`), and **Neon PostgreSQL**.

> **Important Scope Note:** This implementation demonstrates end-to-end Firebase Cloud Messaging using **Firebase Installation IDs (FIDs)**, Neon-backed notification history, and teacher-scoped school notices. It is a teacher-side showcase feature rather than a full multi-tenant school ERP.

---

## Client Config vs. Server Admin Private Key (Critical Security Distinction)

| File | Where it belongs | Sensitivity | Commit to GitHub? |
|---|---|---|---|
| `google-services.json` | `android/app/google-services.json` | Contains public Firebase client/app identifiers (`com.algions.schoolmanagement`). Restrict API keys in Google Cloud Console. | Normally included when building Android in CI/shared repos (never confuse with Admin credentials). |
| `*-firebase-adminsdk-*.json` | Converted to Base64 in Render env var `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` | **Private Admin credential** with server privileges to send FCM pushes. | **NEVER commit to GitHub** or copy into `android/`. Root `.gitignore` ignores common filenames automatically. |

---

## 1. Create / Configure Your Firebase Project

1. Open the [Firebase Console](https://console.firebase.google.com/) and create or select a project.
2. Click **Add app → Android**.
3. Enter the exact Android package name / application ID:
   ```text
   com.algions.schoolmanagement
   ```
4. Download `google-services.json` and save it to:
   ```text
   android/app/google-services.json
   ```
   *(Without `google-services.json`, Android still compiles cleanly and shows `"Push setup required"` while keeping the in-app inbox functional.)*
5. Ensure **Firebase Cloud Messaging API (V1)** is enabled under **Project Settings → Cloud Messaging**.

---

## 2. Generate the Firebase Admin Private Key for Render

1. In Firebase Console, open **Project Settings → Service Accounts**.
2. Select **Java** and click **Generate new private key** to download the JSON file.
3. Convert that downloaded JSON file to a single-line Base64 string in **Windows PowerShell**:
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\path\to\firebase-service-account.json"))
   ```
4. Open **Render Dashboard → algions-school-backend → Environment**:
   - Add or update `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` with the Base64 string above.
   - Change `FIREBASE_ENABLED` from `"false"` to `"true"`.
   - Confirm `APP_SHOWCASE_MODE` is `"true"` (for demo notice seeding, `Send test push`, and `Create demo announcement` controls).
   - Keep existing Neon PostgreSQL variables (`SPRING_DATASOURCE_*`), `JWT_SECRET`, `BOOTSTRAP_TEACHER_*`, and `APP_DEMO_DATA_ENABLED=false` unchanged.
5. Save changes and trigger a Render deploy (or push an approved backend update to `main` where `autoDeployTrigger: commit` deploys automatically).

> **Note:** On subsequent Blueprint syncs, Render does not re-prompt for `sync: false` secrets such as `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` or Neon credentials. Manage secret updates directly in the Render Dashboard.

---

## 3. Verification Checklist (Real Device / Play Services Emulator Required)

Because automated headless verification cannot run Google Play services push delivery without a device/emulator or your Firebase project files, run this manual check after installing an APK built with your `android/app/google-services.json`:

1. Confirm backend health returns `200 OK`:
   ```bash
   curl -i https://algions-school-backend.onrender.com/api/v1/health
   ```
   *(The health endpoint intentionally never reveals Firebase credentials or project IDs.)*
2. Sign in as your teacher account in the Android app.
3. Accept the Android 13+ **Enable notifications** prompt (or verify the `"Not now"` fallback works without blocking inbox/classes/attendance).
4. Open the header notification bell → verify **Showcase Demo Tools** reports `Push configured`.
5. Test all states:
   - **Foreground push:** Tap **Send test push** → notification saves to Neon inbox and displays once as an Android notification.
   - **Background push:** Put the app in background, trigger test push via another session/API → Android system tray displays it once.
   - **Force-stopped / task removed:** Test on a physical Play Services device (note OEM battery restrictions on some Android vendors may delay background wakeups).
   - **Notification tap deep link:** Tap any system notification → opens ALGIONS SCHOOL directly to Notification Centre and opens the authoritative item detail, marking it read and clearing unread count badge.
   - **Showcase announcement:** Tap **Create demo announcement** → publishes to **School Notices** on Home and sends one FCM notification.
   - **Attendance events:** Submit manual attendance or scan QR check-in → creates one post-commit summary/check-in inbox alert.

> **Truthful Delivery Status:** `"Accepted by FCM"` indicates Firebase Cloud Messaging HTTP v1 accepted the request from the backend; it does not guarantee final OEM OS tray rendering on an offline or restricted handset.
