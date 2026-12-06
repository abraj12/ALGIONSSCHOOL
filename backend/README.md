# Algions AI Labs Pvt Ltd School -- Backend

Spring Boot (Java 21) REST API for the Algions AI Labs Pvt Ltd School teacher-side Android app.

## Stack
- Spring Boot 4, Spring Security (stateless JWT), Spring Data JPA
- H2 in-memory database (resets on restart; demo data auto-reseeds)
- JWT via jjwt

## Run locally
```bash
./mvnw spring-boot:run
```
Server starts on `http://localhost:8080`.

## Demo credentials
A demo teacher, 3 classes and their students are seeded automatically on
startup (synthetic data only -- no real student information).

- Email: `teacher@algions.edu`
- Password: `AlgionsDemo@2026`

Override with env vars `BOOTSTRAP_TEACHER_EMAIL` / `BOOTSTRAP_TEACHER_PASSWORD` /
`BOOTSTRAP_TEACHER_NAME` for a different account.

## API
All endpoints except `/api/v1/health` and `/api/v1/auth/login` require
`Authorization: Bearer <token>`.

- `POST /api/v1/auth/login` -- `{ email, password }` -> JWT
- `GET /api/v1/classes` -- the signed-in teacher's classes, each with its weekly schedule
- `GET /api/v1/classes/{classId}/roster` -- today's attendance per student
- `POST /api/v1/classes/{classId}/attendance` -- `{ records: [{studentId, status}] }`
- `POST /api/v1/classes/{classId}/attendance/qr-checkin` -- `{ qrCode }` marks that student present
- `GET /api/v1/classes/{classId}/attendance/history?days=7`
- `POST /api/v1/devices/fcm-installations` / `DELETE /api/v1/devices/fcm-installations` -- register or unregister the current teacher's Firebase Installation ID (FID)
- `GET /api/v1/notifications` (`filter=ALL|UNREAD`, `page`, `size`) & `GET /api/v1/notifications/unread-count`
- `GET /api/v1/notifications/{notificationId}`, `PATCH /api/v1/notifications/{notificationId}/read`, `PATCH /api/v1/notifications/read-all`
- `GET /api/v1/notifications/preferences` & `PUT /api/v1/notifications/preferences`
- `GET /api/v1/notices` & `GET /api/v1/notices/{noticeId}` -- teacher-scoped school notices
- `GET /api/v1/showcase/notification-capabilities`, `POST /api/v1/showcase/notifications/test`, `POST /api/v1/showcase/notifications/reminder`, `POST /api/v1/showcase/notices` -- available when `APP_SHOWCASE_MODE=true` (authenticated and targets only the signed-in teacher)

A teacher can only ever see or mark attendance for their own assigned classes
(enforced server-side, not just hidden in the UI).

## Firebase Cloud Messaging & Showcase Mode
- Tables managed via JPA/Hibernate (`ddl-auto=update`): `device_installations`, `teacher_notifications`, `school_notices`, and `notification_preferences`.
- When `FIREBASE_ENABLED=false` (default local setting), startup succeeds without credentials, notifications persist in H2/Neon with status `NOT_CONFIGURED`, and all inbox/notices flows remain operational.
- When `FIREBASE_ENABLED=true`, `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` is decoded in memory to dispatch FCM HTTP v1 pushes by Firebase Installation ID (`Message.Builder.setFid`). Never commit Admin JSON files.
- See [`docs/FCM_SHOWCASE_SETUP.md`](../docs/FCM_SHOWCASE_SETUP.md) for Firebase setup steps.

## Deploying (Render Blueprint + Neon PostgreSQL)
Deployment is configured via the root [`render.yaml`](../render.yaml) Blueprint
and [`backend/Dockerfile`](Dockerfile). See
[`docs/RENDER_DEPLOYMENT.md`](../docs/RENDER_DEPLOYMENT.md) for the full setup
guide (connecting GitHub, Neon PostgreSQL JDBC/SSL env vars, JWT secret
generation, and updating Android `API_BASE_URL` in
`app/src/main/java/com/algions/schoolmanagement/network/ApiClient.kt`).

## Known limitations
- H2 is in-memory locally: data resets on restart unless connected to Neon PostgreSQL via `SPRING_DATASOURCE_*`.
- Showcase announcements and test pushes target only the authenticated teacher's own registered app installations (this app is a teacher showcase, not a multi-tenant parent/admin broadcast portal).
