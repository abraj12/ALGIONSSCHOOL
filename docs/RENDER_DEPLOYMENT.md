# Render Deployment Guide (ALGIONS SCHOOL Backend + Neon PostgreSQL)

This guide explains how to deploy and maintain the **ALGIONS SCHOOL** Spring Boot backend on **Render** using the root [`render.yaml`](../render.yaml) Blueprint and an independent **Neon** PostgreSQL database.

## Architecture Overview

1. **GitHub** (`abraj12/ALGIONSSCHOOL`, branch `main`) stores the source code.
2. **Render** hosts the Spring Boot Docker web service (`algions-school-backend`) in Singapore.
3. **Neon** hosts the managed PostgreSQL database independently from Render.
4. **Android App** communicates with the Render backend over HTTPS.
5. **Spring Boot Backend** connects to Neon via PostgreSQL JDBC with SSL (`sslmode=require`).

> **Important:** Neon is an independent database service and must be maintained, backed up, and scaled separately from Render. Do **not** provision a Render PostgreSQL database or use H2 in production.

---

## 1. Obtain and Prepare Neon PostgreSQL Credentials

1. Sign in to the [Neon Console](https://console.neon.tech/) and select (or create) your project and database.
2. Open **Dashboard → Connection Details**.
3. Select the **Pooled connection** option (recommended for serverless/web backends) and inspect the PostgreSQL connection string, which looks like:
   ```text
   postgresql://NEON_USER:NEON_PASSWORD@NEON_POOLED_HOST/NEON_DATABASE?sslmode=require
   ```
4. Convert that URI into separate Spring Boot values:
   - **`SPRING_DATASOURCE_URL`** (do **not** embed username or password in the URL):
     ```text
     jdbc:postgresql://NEON_POOLED_HOST/NEON_DATABASE?sslmode=require
     ```
   - **`SPRING_DATASOURCE_USERNAME`**: `NEON_USER`
   - **`SPRING_DATASOURCE_PASSWORD`**: `NEON_PASSWORD`

> Keep `sslmode=require` at the end of the JDBC URL. If Neon provides `channel_binding=require`, you may keep or omit it as supported by your PostgreSQL driver, while always keeping `sslmode=require`.

---

## 2. Connect GitHub and Create the Render Blueprint

1. Sign in to the [Render Dashboard](https://dashboard.render.com/).
2. If Render is not yet connected to GitHub, authorize Render for the `abraj12/ALGIONSSCHOOL` repository under **Account Settings → GitHub**.
3. Click **New + → Blueprint**.
4. Select repository `abraj12/ALGIONSSCHOOL` and branch **`main`**.
5. Render automatically detects the root **`render.yaml`** Blueprint (`algions-school-backend`).
6. During **initial Blueprint creation**, Render prompts you for all `sync: false` secret/manual environment variables:
   - `SPRING_DATASOURCE_URL` → `jdbc:postgresql://NEON_POOLED_HOST/NEON_DATABASE?sslmode=require`
   - `SPRING_DATASOURCE_USERNAME` → your Neon database username
   - `SPRING_DATASOURCE_PASSWORD` → your Neon database password
   - `BOOTSTRAP_TEACHER_EMAIL` → initial teacher login email
   - `BOOTSTRAP_TEACHER_PASSWORD` → initial teacher password (**minimum 12 characters**, enforced by `TeacherBootstrap`)
   - `BOOTSTRAP_TEACHER_NAME` → initial teacher display name
7. Click **Apply** to create and deploy the service.

> **Important `sync: false` Behavior:** Render only prompts for `sync: false` environment variables during **initial Blueprint creation**. Subsequent Blueprint syncs do **not** prompt for them again. To rotate database or bootstrap credentials later, update them directly in **Render Dashboard → algions-school-backend → Environment** and redeploy.

---

## 3. Environment Variables Reference

| Variable | Source in `render.yaml` | Purpose |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `sync: false` (Dashboard secret) | Neon PostgreSQL JDBC URL with `?sslmode=require`. |
| `SPRING_DATASOURCE_USERNAME` | `sync: false` (Dashboard secret) | Neon database username. |
| `SPRING_DATASOURCE_PASSWORD` | `sync: false` (Dashboard secret) | Neon database password. |
| `SPRING_DATASOURCE_DRIVER_CLASS_NAME` | `org.postgresql.Driver` | Selects the PostgreSQL JDBC driver instead of local H2. |
| `SPRING_JPA_DATABASE_PLATFORM` | `org.hibernate.dialect.PostgreSQLDialect` | Selects the Hibernate PostgreSQL dialect. |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | `update` | Keeps tables aligned for initial deployment. *(Introduce Flyway or Liquibase migrations before destructive production schema changes.)* |
| `SPRING_JPA_SHOW_SQL` | `"false"` | Prevents SQL statement logging in production. |
| `JWT_SECRET` | `generateValue: true` | Auto-generated random Base64-encoded 256-bit HMAC secret compatible with `JwtService`. |
| `BOOTSTRAP_TEACHER_EMAIL` | `sync: false` (Dashboard input) | Initial teacher email (created once if absent; never overwritten on redeploy). |
| `BOOTSTRAP_TEACHER_PASSWORD` | `sync: false` (Dashboard secret) | Initial teacher password (must be ≥ 12 characters). |
| `BOOTSTRAP_TEACHER_NAME` | `sync: false` (Dashboard input) | Initial teacher display name. |
| `APP_DEMO_DATA_ENABLED` | `"false"` | Disables `DemoDataSeeder` and demo fallback credentials in production. |
| `APP_TIMEZONE` | `Asia/Kolkata` | School calendar timezone for attendance dates and history boundaries. |
| `FIREBASE_ENABLED` | `"false"` (toggle `"true"` in Dashboard) | Enables Firebase Admin SDK once `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` is configured. |
| `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64` | `sync: false` (Dashboard secret) | Base64-encoded Firebase Admin service-account JSON kept strictly in memory (see [FCM Showcase Setup](FCM_SHOWCASE_SETUP.md)). |
| `APP_SHOWCASE_MODE` | `"true"` | Enables showcase sample notice/notification seeding and authenticated self-targeted demo controls. |
| `PORT` | Injected automatically by Render | Read by `server.port=${PORT:8080}` in `application.properties`. |

### How `JWT_SECRET` Works

`JwtService` decodes `app.jwt.secret` (`${JWT_SECRET:...}`) using `Decoders.BASE64.decode(secret)` and creates an HMAC-SHA key via `Keys.hmacShaKeyFor(...)`. Render's `generateValue: true` creates a cryptographically random, Base64-encoded 256-bit value on first Blueprint creation, matching `JwtService` with no code changes required.

---

## 4. Automatic Deployment & Updating the Backend

- The Blueprint sets `autoDeployTrigger: commit` on branch **`main`**.
- `rootDir: backend` builds from `backend/Dockerfile` (`dockerContext: .`).
- `buildFilter` triggers a backend rebuild when files under `backend/**` or `render.yaml` change, while ignoring `android/**`, `docs/**`, and `**/*.md` changes.

### Day-to-Day Update Workflow

1. Edit backend code locally in Antigravity or VS Code.
2. Run backend tests locally (H2 runs automatically when `SPRING_DATASOURCE_*` env vars are unset):
   ```bash
   cd backend
   ./mvnw test
   ```
3. Commit and push to GitHub:
   ```bash
   git add <backend-files>
   git commit -m "Describe backend change"
   git push origin main
   ```
4. Render detects the new commit, rebuilds the Docker image, deploys the new container, and keeps all existing Neon database records intact.

---

## 5. Testing, Logs, and Manual Redeploy

### Inspect Render Build and Runtime Logs

1. Open **Render Dashboard → algions-school-backend**.
2. Click **Events** to view deploy history, or select the active/latest deploy to view **Build Logs**.
3. Open the **Logs** tab to inspect live Spring Boot startup and runtime logs.

### Test the Health Endpoint

`GET /api/v1/health` is publicly permitted in `SecurityConfig` and does not expose database credentials or sensitive internals:

```bash
curl -i https://<your-render-service>.onrender.com/api/v1/health
```

Expected response (`200 OK`):

```json
{
  "status": "UP",
  "application": "Algions AI Labs Pvt Ltd School Backend",
  "version": "1.0.0"
}
```

### Manually Redeploy

In **Render Dashboard → algions-school-backend → Manual Deploy**, choose:
- **Deploy latest commit** (reuses build cache), or
- **Clear build cache & deploy** (clean Maven/Docker build).

---

## 6. Troubleshooting Neon PostgreSQL Connections

- **Wrong URL scheme:** Ensure `SPRING_DATASOURCE_URL` starts with `jdbc:postgresql://` (not `postgresql://` or `postgres://`).
- **Missing SSL parameter:** Ensure `?sslmode=require` is included in `SPRING_DATASOURCE_URL`.
- **Credentials embedded in URL:** Remove `user:password@` from the URL and place them in `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`.
- **Wrong dialect or driver:** Verify `SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.postgresql.Driver` and `SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.PostgreSQLDialect`.
- **Neon compute suspended / cold start:** Neon free-tier databases suspend after inactivity and Render free instances spin down after idle periods; the first request after idle may take several seconds while both wake up.
- **Bootstrap startup failure:** Check Render **Logs** for `"Initial teacher password must contain at least 12 characters"` if `BOOTSTRAP_TEACHER_PASSWORD` is too short.

---

## 7. Security Rules — Never Commit These to GitHub

Never commit any of the following into source control:
- `SPRING_DATASOURCE_PASSWORD` or any Neon URL containing embedded credentials
- Production `JWT_SECRET`
- Production `BOOTSTRAP_TEACHER_PASSWORD` or private teacher credentials
- `.env` files containing real secrets
