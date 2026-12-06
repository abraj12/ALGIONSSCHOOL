# Algions AI Labs Pvt Ltd School — Teacher App

A production-style teacher portal for schools: sign in, view assigned
classes and their weekly timetable, and take daily attendance either by
hand or by scanning each student's ID-card QR code. The Android client
talks to a real, independently deployed backend — there is no hard-coded
business data anywhere in the UI.

**Default backend URL (emulator):** `http://10.0.2.2:8080/`
**Demo login:** `teacher@algions.edu` / `AlgionsDemo@2026`

---

## Table of contents

- [Download ALGIONS SCHOOL (Android APK)](#download-algions-school-android-apk)
- [Features](#features)
- [Architecture](#architecture)
- [Tech stack](#tech-stack)
- [Project structure](#project-structure)
- [Getting started](#getting-started)
- [API reference](#api-reference)
- [Security](#security)
- [Known limitations](#known-limitations)

---

## Download ALGIONS SCHOOL (Android APK)

Download the latest signed Android release APK directly from GitHub Releases:

- **Latest Release:** https://github.com/abraj12/ALGIONSSCHOOL/releases/latest
- **Requirements:** Android 8.0 Oreo (API 26) or newer, active internet connection, and valid teacher credentials.

### Install on Android
1. Open https://github.com/abraj12/ALGIONSSCHOOL/releases/latest on your Android phone.
2. Under **Assets**, tap `ALGIONS-SCHOOL-v*.apk` to download it (optional: verify integrity against the accompanying `.sha256` file).
3. Tap the downloaded APK and allow **Install unknown apps** for your browser or file manager if Android prompts you.
4. Open **ALGIONS SCHOOL** and sign in with your teacher account.

### Upgrading Later
- Future tagged releases are signed with the same permanent release certificate, so new APKs update cleanly **in place** without losing your local notification preferences or session.
- If you previously installed a local **debug** build from Android Studio, uninstall that debug build once before installing the official signed release APK.

> Maintainers: see [`docs/ANDROID_RELEASE_SIGNING.md`](docs/ANDROID_RELEASE_SIGNING.md) for keystore generation, GitHub Secrets setup, and creating tagged releases (`v*`).

---

## Features

**Classes & timetable**
- A teacher sees only the classes assigned to them, pulled live from the backend.
- Each class carries a real weekly schedule; tapping a class shows the full
  Monday–Saturday timetable, not just "today."
- Class cards show a time-aware status at a glance — **Ongoing**,
  **Upcoming**, **Missed** (unmarked after the period ended), or **Marked**
  — computed from the current time against that class's schedule.

**Attendance**
- Manual roll-call: mark each student Present / Absent / Late from the roster.
- QR check-in: scan a student's ID-card QR code with the camera to mark
  them present instantly — built on CameraX + ML Kit, with a live preview
  and a cooldown so one scan can't double-fire.
- The app never shows a success state the server hasn't actually
  confirmed; a submission failure keeps the teacher on the review screen
  with the real error instead of a false "done."

**Notifications & School Notices (FCM Showcase)**
- Header bell badge and **Notifications Centre** (`All` / `Unread` filters, mark read / mark all read, detail view, and Android system notification deep linking).
- Real backend **School Notices** feed (`/api/v1/notices`) with full-text detail modal and retryable error states (no static mock notices in the production repository).
- Firebase Cloud Messaging (FCM) push integration targeted via **Firebase Installation IDs (FIDs)**, Android 13+ runtime permission handling, and per-category push preferences.
- Optional **Showcase Demo Tools** (when `APP_SHOWCASE_MODE=true`): test push trigger, on-demand class reminder, and showcase announcement composer targeted strictly to the signed-in teacher.

**Reliability & UX**
- Full-screen offline state when the device itself has no internet,
  separate from backend errors (which show inline with Retry).
- Calm, specific error messages for timeouts, server errors, and expired
  sessions instead of raw exceptions or silent failures.
- Loading and empty states throughout — classes, rosters, and history
  never show stale or placeholder data as if it were real.

**Security**
- Stateless JWT authentication; the token is stored in
  `EncryptedSharedPreferences` (AES-256-GCM via the Android Keystore),
  never in plain text or logged.
- Every attendance and roster endpoint is scoped server-side to the
  signed-in teacher's own classes — not just hidden in the UI.

---

## Architecture

Two independently deployable services: a Kotlin/Compose Android client and
a Spring Boot REST API, talking over HTTPS with JWT bearer auth.

```mermaid
flowchart TB
    subgraph Android["Android App (Kotlin + Jetpack Compose)"]
        UI["Compose Screens\nLogin · Dashboard · Roster · QR Scanner"]
        REPO["RemoteTeacherDashboardRepository"]
        NET["Retrofit + OkHttp\nAuthInterceptor"]
        STORE["EncryptedSharedPreferences\n(JWT token)"]
        UI --> REPO --> NET
        NET --> STORE
    end

    subgraph Backend["Spring Boot Backend"]
        SEC["JwtAuthenticationFilter\n+ SecurityConfig"]
        CTRL["Controllers\nAuth · Class · Attendance"]
        SVC["Services\nownership checks,\nbusiness rules"]
        REPOJ["Spring Data JPA\nRepositories"]
        DB[("PostgreSQL (Neon) / H2 (dev)\nTeacher · SchoolClass · Student\nAttendance · Notification\nSchoolNotice · DeviceInstallation")]
        SEC --> CTRL --> SVC --> REPOJ --> DB
    end

    FCM["Firebase Cloud Messaging\n(HTTP v1 via FID)"]
    SVC -. "Optional push dispatch" .-> FCM
    FCM -. "Push + Deep Link" .-> UI

    NET -- "HTTPS + Bearer JWT" --> SEC
```

**Request flow for attendance (manual or QR):**

1. The app sends `Authorization: Bearer <token>` with every request after login.
2. `JwtAuthenticationFilter` validates the token and loads the teacher's identity
   into the security context — no session state is kept server-side.
3. The service layer re-checks that the requested class actually belongs
   to that teacher before reading or writing anything (`AttendanceService`,
   `ClassService`) — ownership is enforced in code, not assumed from the UI.
4. A write (manual submit or QR check-in) upserts `Attendance` rows and
   returns the server's recomputed summary; the app only shows success
   once that response comes back.

---

## Tech stack

| Layer | Technology |
|---|---|
| Android UI | Kotlin, Jetpack Compose, Material 3 |
| Networking | Retrofit, OkHttp, Gson |
| Camera / QR | CameraX, ML Kit Barcode Scanning |
| Secure storage | AndroidX Security-Crypto (`EncryptedSharedPreferences`) |
| Backend | Java 21, Spring Boot 4, Spring Web MVC |
| Auth | Spring Security (stateless), JWT (`jjwt`) |
| Notifications | Firebase Cloud Messaging (FID), Firebase Admin Java SDK, WorkManager |
| Persistence | Spring Data JPA, Hibernate, PostgreSQL (Neon) / H2 (dev) |
| Deployment | Docker, Render (free tier) |

---

## Project structure

```
algions-school-management/
├── android/                          Kotlin + Jetpack Compose app
│   └── app/src/main/java/com/algions/schoolmanagement/
│       ├── MainActivity.kt           App root: auth state, permission flow, deep links
│       ├── auth/TokenStore.kt        Encrypted JWT + FID sync storage
│       ├── network/                  Retrofit API, DTOs, connectivity check
│       ├── notifications/            FCM service, FID sync worker, Inbox, Settings, Showcase UI
│       └── dashboard/
│           ├── TeacherDashboardScreen.kt   Home · Classes · Attendance · Profile
│           ├── DashboardModels.kt          UI models, timetable/status logic
│           ├── attendance/                 Roll-call flow (manual + QR)
│           ├── scanner/QrScannerScreen.kt  CameraX + ML Kit QR scanning
│           └── data/                       Repository (real + interface)
│
└── backend/                           Spring Boot REST API
    └── src/main/java/com/algions/backend/
        ├── controller/                Auth, Class, Attendance, Device, Notification, Notice, Showcase
        ├── service/                   Ownership checks, attendance events, FCM dispatch, showcase seeder
        ├── entity/                    Teacher, SchoolClass, ClassSchedule, Student, Attendance,
        │                              DeviceInstallation, Notification, SchoolNotice, NotificationPreference
        ├── repository/                Spring Data JPA repositories
        ├── security/                  JWT filter + token service
        └── config/                    SecurityConfig, FirebaseAdminConfig, API error handling
```

---

## Getting started

### Backend
```bash
cd backend
./mvnw spring-boot:run
```
Starts on `http://localhost:8080`. A demo teacher, 3 classes, their weekly
schedules, and synthetic students are seeded automatically on first run —
see [`backend/README.md`](backend/README.md) for the full API contract and
deployment steps.

### Android
Start the local backend above, then open `android/` in Android Studio and
run it. Debug builds connect to `http://10.0.2.2:8080/` (override via
`-PdevApiBaseUrl=...`), and release builds connect to
`https://algions-school-backend.onrender.com/`. See
[`docs/FCM_SHOWCASE_SETUP.md`](docs/FCM_SHOWCASE_SETUP.md) for Firebase Cloud
Messaging setup and [`docs/ANDROID_RELEASE_SIGNING.md`](docs/ANDROID_RELEASE_SIGNING.md)
for release APK signing and tagged GitHub Releases.

---

## API reference

All endpoints except `/api/v1/health` and `/api/v1/auth/login` require
`Authorization: Bearer <token>`.

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/auth/login` | Exchange email/password for a JWT |
| `GET` | `/api/v1/classes` | The signed-in teacher's classes + weekly schedule |
| `GET` | `/api/v1/classes/{classId}/roster` | Today's attendance per student |
| `POST` | `/api/v1/classes/{classId}/attendance` | Submit manual attendance records |
| `POST` | `/api/v1/classes/{classId}/attendance/qr-checkin` | Mark a student present by QR code |
| `GET` | `/api/v1/classes/{classId}/attendance/history` | Recent daily attendance summaries |
| `POST` / `DELETE` | `/api/v1/devices/fcm-installations` | Register or unregister Firebase Installation ID (FID) |
| `GET` / `PATCH` | `/api/v1/notifications`, `.../read`, `.../read-all` | Teacher notification inbox and read-state controls |
| `GET` / `PUT` | `/api/v1/notifications/preferences` | Per-category push alert preferences |
| `GET` | `/api/v1/notices`, `/api/v1/notices/{noticeId}` | Teacher-scoped school notices and details |
| `GET` / `POST` | `/api/v1/showcase/...` | Authenticated self-targeted showcase test push & announcement tools |

Full request/response shapes are documented in
[`backend/README.md`](backend/README.md).

---

## Security

- **No secrets are committed.** The JWT signing key and demo credentials
  come from environment variables (`JWT_SECRET`, `BOOTSTRAP_TEACHER_EMAIL`,
  `BOOTSTRAP_TEACHER_PASSWORD`, `BOOTSTRAP_TEACHER_NAME`), with safe-for-demo
  defaults used only when nothing is set.
- **Server-side authorization, not UI hiding.** Every class, roster, and
  attendance lookup re-verifies that the class belongs to the authenticated
  teacher before touching the database.
- **Secure token storage.** The Android app keeps its session token in
  `EncryptedSharedPreferences`, backed by the Android Keystore
  (AES-256-GCM) — never in plain text, never logged.
- **Stateless auth.** The backend keeps no server-side session; every
  request is authenticated independently from its bearer token.
- **Fail-safe release signing.** Signed APK builds require external keystore
  credentials (`ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`,
  `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`); `assembleRelease` aborts cleanly
  if signing credentials are absent rather than producing an unsigned APK. See
  [`docs/ANDROID_RELEASE_SIGNING.md`](docs/ANDROID_RELEASE_SIGNING.md).

---

## Known limitations

- Default backend host: debug builds target `http://10.0.2.2:8080/` (overridable via `-PdevApiBaseUrl`); release builds target `https://algions-school-backend.onrender.com/`.
- Real FCM push delivery requires `android/app/google-services.json` from your Firebase Console project and `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` + `FIREBASE_ENABLED=true` on Render (see [`docs/FCM_SHOWCASE_SETUP.md`](docs/FCM_SHOWCASE_SETUP.md)). Without Firebase keys, the in-app inbox and notices continue operating without push delivery.
- Showcase announcement and test-push controls are strictly self-targeted to the signed-in teacher account (no multi-tenant admin/parent portal).
- If deployed on Render's free tier, the instance spins down after inactivity; the first request after idle takes several seconds to wake up.
