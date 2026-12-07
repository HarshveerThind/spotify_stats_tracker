# Spotify Stats Tracker

A single-user Spotify listening stats tracker. It pulls your recently played tracks from Spotify, works out how long you actually listened to each one and whether you skipped it, and shows daily stats, a 30 day summary, your most skipped tracks and a CSV export.

The backend is Spring Boot (ported from an earlier Flask version). The React frontend is unchanged and talks to the backend on port 5000.

## Stack

- Java 21, Spring Boot 3.5
- Spring Security with OAuth2 login (Spotify as the provider)
- Spring Data JPA with PostgreSQL, schema managed by Flyway
- Spring `RestClient` for the Spotify Web API, with retry handling
- `@Scheduled` background sync job (off by default)
- JUnit 5, MockMvc, MockRestServiceServer, H2 for tests
- Docker and docker compose for deployment, GitHub Actions for CI
- Frontend: React, Vite, Tailwind

## Project layout

```
backend/                      Spring Boot backend
  src/main/java/.../
    config/                   security, CORS and app settings
    controller/               REST endpoints
    service/                  ingest, rollups, stats, tokens
    client/                   Spotify API and token clients
    repository/               Spring Data JPA repositories and query projections
    entity/                   JPA entities
    dto/                      JSON response shapes
    security/                 login success/failure handlers, 401 handling
    job/                      scheduled sync
    util/                     time, skip rule, CSV helpers
  src/main/resources/
    application.yml
    db/migration/             Flyway SQL migrations
  Dockerfile
frontend/                     React app
docker-compose.yml            PostgreSQL + backend
.env.example                  settings template
```

## How it works

1. **Login.** `GET /login` sends you to Spotify. Spring Security handles the OAuth2 authorization code flow, including the `state` check, and Spotify redirects back to `/callback`. The app saves your profile and refresh token in PostgreSQL, keeps the short-lived access token in your session only, and redirects to the frontend.
2. **Sync.** `POST /sync-recent` asks Spotify for everything played since the last sync (using a saved cursor), stores new artists, tracks and plays, and skips plays it already has.
3. **Listening time and skips.** Spotify only says when a track started. Listening time is the gap until the next play, capped at the track length. A play counts as a skip if it lasted under 30 seconds or under 25% of the track. The newest play stays empty until the next sync fills it in.
4. **Daily rollups.** Every day touched by a sync gets its `daily_totals` row rebuilt: minutes listened, repeats, skips, top track and top artist.
5. **Retries.** Calls to Spotify retry once on a 401 (after refreshing the token), once on a 429 (after waiting for `Retry-After`) and once on a 5xx or network error.

## Endpoints

| Method | Path | What it does |
|---|---|---|
| GET | `/` | Health check |
| GET | `/login` | Starts Spotify login |
| GET | `/callback` | Spotify redirects here after login (handled by Spring Security) |
| POST | `/refresh-token` | Mints a new access token from the stored refresh token |
| POST | `/sync-recent` | Pulls new plays from Spotify and rebuilds the touched days |
| GET | `/api/recent` | Last 20 plays |
| GET | `/api/summary/last30` | Totals plus top 5 tracks and artists for the last 30 days |
| GET | `/api/heatmap?start=YYYY-MM-DD&end=YYYY-MM-DD` | Daily rows (defaults to the last 30 days) |
| GET | `/api/most-skipped?window=30d` | Tracks ranked by skips |
| GET | `/api/export/last30.csv` | CSV of the last 30 days |

Everything except `/`, `/login` and `/callback` needs a logged-in session. Without one, you get `401 {"error":"unauthorized"}` (plain text for the CSV).

## Spotify app setup

1. Create an app at https://developer.spotify.com/dashboard.
2. Add `http://localhost:5000/callback` as a redirect URI (use your real domain in production).
3. Copy the client ID and client secret into your `.env`.

## Environment variables

Copy `.env.example` to `.env` and fill it in. The backend reads `.env` automatically when you run it from `backend/` or the project root, and docker compose passes it to the container.

| Variable | Default | Purpose |
|---|---|---|
| `CLIENT_ID` | required | Spotify app client ID |
| `CLIENT_SECRET` | required | Spotify app client secret |
| `SPOTIFY_REDIRECT_URI` | `http://localhost:5000/callback` | Must match the redirect URI in the Spotify dashboard |
| `FRONTEND_URL` | `http://localhost:5173` | Allowed CORS origin and where login redirects to |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/spotify_stats` | Database URL |
| `SPRING_DATASOURCE_USERNAME` | `spotify` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | `spotify` | Database password |
| `SESSION_COOKIE_SECURE` | `false` | Set to `true` when served over HTTPS |
| `SYNC_JOB_ENABLED` | `false` | Turns on the background sync for all users |
| `SYNC_JOB_CRON` | `0 0 * * * *` | Sync schedule (Spring cron, this one is hourly) |
| `PORT` | `5000` | Backend port |

## Run locally

You need Java 21 and Maven 3.9+ (or open `backend` in IntelliJ, which bundles Maven), plus Node for the frontend.

Start just the database with docker compose:

```bash
cp .env.example .env        # then fill in CLIENT_ID and CLIENT_SECRET
docker compose up -d db
```

Run the backend:

```bash
cd backend
mvn spring-boot:run
```

Flyway creates the tables on first start. Check it is up with `curl http://localhost:5000/`.

Run the frontend in another terminal:

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173, click "Authorize with Spotify", then "Sync now".

## Run the tests

```bash
cd backend
mvn test
```

Tests use an in-memory H2 database in PostgreSQL mode and mock the Spotify API, so they need no database, no network and no Spotify keys. GitHub Actions runs them on every push (`.github/workflows/backend-ci.yml`).

## Deploy with docker compose

On a server with Docker installed:

```bash
cp .env.example .env
# set CLIENT_ID, CLIENT_SECRET, a strong POSTGRES_PASSWORD,
# and SPOTIFY_REDIRECT_URI / FRONTEND_URL for your domain
docker compose up -d --build
```

This builds the backend image, starts PostgreSQL with a persistent volume, waits for it to be healthy, then starts the backend on port 5000.

For a public deployment:

- Put the backend behind HTTPS (for example Nginx or Caddy as a reverse proxy) and set `SESSION_COOKIE_SECURE=true`. The app already respects `X-Forwarded-*` headers, so the OAuth redirect URI works behind a proxy.
- Update the redirect URI in the Spotify dashboard to match `SPOTIFY_REDIRECT_URI`.
- The frontend currently points at `http://localhost:5000` in `frontend/src/utils/api.js` and the login buttons. Change those to your backend URL, then deploy the built frontend (`npm run build`) to any static host.
- The session cookie is `SameSite=Lax`, so the frontend and backend should share the same site (for example `app.example.com` and `api.example.com`).
