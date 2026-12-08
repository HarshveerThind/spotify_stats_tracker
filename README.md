# track.stack — Spotify Stats Tracker

A neon-green, near-black Spotify dashboard with pixel headings and hard terminal-style borders, backed by **Java 21 and Spring Boot**. Connect Spotify to see top tracks and artists, sync recent plays, explore captured listening activity, and export daily stats. Visitors can explore an interactive, clearly labelled demo before connecting.

React ships **inside the Spring Boot JAR**. Deployment is one application container plus PostgreSQL; no separate frontend host or API URL editing is needed in production.

[Open the live AWS deployment](https://trackstack.18.222.33.89.sslip.io/). Spotify account access follows the developer app's allowlist; the demo is available to visitors.

Pushing to **`master`** automatically builds and deploys the app through [GitHub Actions](https://github.com/HarshveerThind/spotify_stats_tracker/actions/workflows/deploy.yml). Other branches run the build checks without deploying. See [deployment operations and rollback](deploy/README.md#automatic-deployment).

![track.stack dashboard showing fictional demo listening stats](docs/dashboard.png)

## What you can see

| Feature | Source and meaning |
| --- | --- |
| Top tracks and artists | Spotify affinity rankings over approximately 4 weeks, 6 months, or 1 year; choose how many to display |
| Captured plays and repeats | Stored plays in a selected 7, 30, or 90 day window |
| Estimated listening minutes | Gaps between captured plays, capped at each track's duration |
| Daily activity graph | UTC daily rollups of captured listening estimates |
| Daily stats page | Any single day in your local time zone: minutes and plays versus the day before, variety, first and last play, an hour-by-hour chart, top tracks and artists, and every captured play (`GET /api/day?date=YYYY-MM-DD&tz=Area/City`) |
| Recent plays | The most recent 20 stored plays |
| Estimated skips | Always-visible panel showing estimates from short gaps between plays, not Spotify skip telemetry |
| CSV export | Daily rows for the last 30 days, keeping the original columns |
| Custom dashboard | Toggle additional panels; preferences stay in the browser |

Top rankings are available after login. The live dashboard syncs available recent plays when opened or revisited (at most once per minute automatically), and refreshes stored history every minute while visible. **Sync now** requests an immediate check. The page shows when Spotify was checked, the latest captured play, and how many new plays were added; a successful check does not guarantee Spotify has published every recent listen. Background collection on AWS still runs every 15 minutes. Rankings are fetched separately so history refreshes do not repeatedly call Spotify's rankings API.

These endpoints do not provide complete lifetime history or exact listening durations. The newest captured play has no duration estimate until a later play is seen. Gaps, pauses, missing history and offline playback affect estimates. The app does not claim Wrapped totals, actual skip counts, mood, danceability or exact play counts for Spotify's top rankings.

## Run with Docker

1. Copy `.env.example` to `.env` and set `CLIENT_ID`, `CLIENT_SECRET`, and a database password.
2. Register `http://127.0.0.1:5000/callback` in your Spotify developer app.
3. Start Docker Desktop or Docker Engine, then run:

```sh
docker compose up --build -d
```

Open **http://127.0.0.1:5000**. Explore the demo, choose **Connect Spotify**, authorize your account, and sync recent history.

PostgreSQL's data volume and the existing Flyway schema are preserved. The Compose project name is explicitly `spotify_stats_tracker`, matching the original checkout name. If an existing deployment used another Compose project name, continue using that name with `docker compose -p YOUR_EXISTING_NAME ...` to attach its existing volume. Removing Docker volumes deletes their stored data.

### Spotify setup

Create or open an app in the [Spotify developer dashboard](https://developer.spotify.com/dashboard). The redirect URI must match `SPOTIFY_REDIRECT_URI` exactly. Use HTTPS in production and `127.0.0.1`, rather than `localhost`, locally. [Redirect URI requirements](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri).

Development mode currently requires a Premium app owner and limits new apps to five allowlisted Spotify users. Add testers under Users Management; login alone does not grant API access to an unlisted user. The demo is available to portfolio visitors without Spotify API access. [Spotify quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes).

## Deploy

For an always-on AWS deployment with HTTPS and scheduled collection, see [the AWS deployment guide](deploy/README.md). It supports PostgreSQL on the same Lightsail server or a separate managed PostgreSQL database.

Build the root `Dockerfile` on a host supporting Java containers and PostgreSQL. Set environment variables in the host's secrets/settings interface:

```text
CLIENT_ID=<Spotify client ID>
CLIENT_SECRET=<Spotify client secret>
SPOTIFY_REDIRECT_URI=https://your-domain.example/callback
FRONTEND_URL=https://your-domain.example
SESSION_COOKIE_SECURE=true
SPRING_DATASOURCE_URL=jdbc:postgresql://<database-host>:5432/spotify_stats
SPRING_DATASOURCE_USERNAME=<database user>
SPRING_DATASOURCE_PASSWORD=<database password>
PORT=5000
```

Register the HTTPS callback with Spotify and route the public hostname to the app's `PORT`. Health check: **`GET /api/health`**. Convert provider `postgres://` URLs to JDBC format and append the provider's required TLS options. Production Compose can use the same image behind an HTTPS reverse proxy.

UI and API share an origin. OAuth state validation, HTTP-only session cookies, CSRF protection and per-user queries are enabled. Sessions are in memory: restarting signs users out, and multiple replicas need shared sessions or sticky routing. Refresh tokens remain in the existing database for optional background sync; restrict database access and use encrypted provider storage/backups.

`SYNC_JOB_ENABLED=true` enables periodic collection. `SYNC_JOB_CRON` is a six-field Spring expression, e.g. `0 */15 * * * *`. Listening data survives restarts, but limited recent history means collection cannot guarantee every play. Logging out ends the browser session; it does not delete history or revoke the Spotify grant. Revoke access in Spotify's Apps settings to stop the integration.

## Develop locally

Requirements: Java 21, Node.js 22, Docker for PostgreSQL. The Maven wrapper downloads the pinned Maven release on first use.

Copy `.env.example` to `.env`. Keep both database passwords equal and set `FRONTEND_URL=http://127.0.0.1:5173`; keep the Spotify callback on port 5000.

```sh
# Repository root:
docker compose -f docker-compose.yml -f compose.dev.yml up -d db

# Terminal 1:
cd backend
sh ./mvnw spring-boot:run

# Terminal 2:
cd frontend
npm ci
npm run dev
```

On Windows use `.\mvnw.cmd` instead of `sh ./mvnw`. Open **http://127.0.0.1:5173**. Vite proxies API/login requests to Spring Boot. Both ports use the same loopback hostname so session cookies survive the OAuth redirect.

To develop the UI without Java or Spotify credentials, run only the frontend commands. The dashboard shows a labelled demo when the backend is unavailable.

## Structure

```text
backend/
  .mvn/, mvnw, mvnw.cmd        Reproducible Maven build
  src/main/java/.../
    client/                   Spotify API, token exchange and bounded retries
    config/, security/        Spring Security, OAuth, CSRF and configuration
    controller/, dto/         HTTP endpoints and response contracts
    service/                  Rankings, ingestion, stats, rollups and tokens
    entity/, repository/      Existing JPA model and user-scoped queries
    job/, util/               Optional sync schedule, time and CSV helpers
  src/main/resources/
    application.yml
    db/migration/             Existing Flyway schema, unchanged
frontend/
  src/components/            Dashboard controls, lists and charts
  src/hooks/                 Session/data state and preferences
  src/data/                  Explicitly fictional demo fixtures
  src/lib/                   API and formatting helpers
Dockerfile                   Builds React and packages one Spring Boot application
compose.dev.yml              Local-only PostgreSQL port binding
.github/workflows/ci.yml      Frontend and backend build
```

The Python prototype, personal CSV and local credential cache were not imported into the deployed application. The Spring Boot port remains the foundation; there is no database redesign or new migration. See [the project audit and stat definitions](docs/project-audit.md).

## Build

```sh
cd frontend
npm ci
npm run build

cd ../backend
sh ./mvnw clean package
```

Docker and GitHub Actions build the dashboard and include it in the Spring Boot JAR. This repository intentionally has no automated test suite or test dependencies. A real Spotify login requires a configured app, allowlisted account, and matching callback.

## API

| Method | Endpoint | Purpose |
| --- | --- | --- |
| GET | `/api/health` | Public health check |
| GET | `/api/csrf` | CSRF token and header name |
| GET | `/login` | Start Spotify OAuth |
| GET | `/callback` | OAuth callback, handled by Spring Security |
| GET | `/api/me` | Current account, no access/refresh tokens |
| GET | `/api/top?type=tracks&time_range=short_term&limit=50` | Top tracks or artists |
| GET | `/api/summary?window=30d` | Captured totals, supports 7d/30d/90d |
| GET | `/api/summary/last30` | Original summary endpoint, preserved |
| GET | `/api/recent` | Last 20 captured plays |
| GET | `/api/heatmap?start=YYYY-MM-DD&end=YYYY-MM-DD` | Daily UTC history |
| GET | `/api/most-skipped?window=30d` | Estimated skip patterns |
| GET | `/api/export/last30.csv` | Original CSV export |
| POST | `/sync-recent` | Capture available recent plays |
| POST | `/refresh-token` | Refresh session access token |
| POST | `/logout` | End session, returns 204 |

Account and stats routes require a session. For POST requests, fetch `/api/csrf` and send its `token` using its `headerName`. OAuth tokens are never sent to the dashboard.
