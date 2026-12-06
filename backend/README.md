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

A teacher can only ever see or mark attendance for their own assigned classes
(enforced server-side, not just hidden in the UI).

## Deploying (Render Blueprint + Neon PostgreSQL)
Deployment is configured via the root [`render.yaml`](../render.yaml) Blueprint
and [`backend/Dockerfile`](Dockerfile). See
[`docs/RENDER_DEPLOYMENT.md`](../docs/RENDER_DEPLOYMENT.md) for the full setup
guide (connecting GitHub, Neon PostgreSQL JDBC/SSL env vars, JWT secret
generation, and updating Android `API_BASE_URL` in
`app/src/main/java/com/algions/schoolmanagement/network/ApiClient.kt`).

## Known limitations
- H2 is in-memory: data resets whenever the service restarts (fine for a demo/assessment).
- No notices backend yet -- the app shows a small static set on the client.
