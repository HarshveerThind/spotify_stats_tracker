# Project audit and stat definitions

## What was already built

The repository's `origin/master` contains the Spring Boot port. `First_Top_Track_Test` is a Python/Spotipy experiment; `origin/step2-oauth` is the intermediate Flask/React app.

The port already had OAuth2 login, refresh-token rotation, session access tokens, Spring Data JPA, PostgreSQL/Flyway, deduplicated ingestion, daily rollups, retries, CSV export and scheduled sync. These remain the foundation. The existing automated tests and test dependencies were removed at the project owner's request; CI builds the application.

The React client was split across separate pages, contained unused starter code and embedded localhost URLs. Docker deployed only the backend. Profile/top-items endpoints and logout UI were missing, despite the top-items scope being requested. CSRF was disabled. Documentation described inferred timing as actual listening time.

## Structure and data preserved

The backend already separates HTTP, application logic, persistence and Spotify integration effectively; moving every class would add churn without improving the app. The frontend is organised into components, hooks, fixtures and helpers; deployment configuration is consolidated at the root.

No entities, existing tables or `V1__create_schema.sql` are changed. Tables remain `user_info`, `artists`, `tracks`, `plays` and `daily_totals`. The original CSV endpoint and columns remain available. Profile/top-item responses are API DTOs, not replacement database models.

The Python branch's modified CSV and credential cache remain preserved separately. That branch historically tracked `.env`, `.cache` and its virtual environment. If that history was published, rotate its Spotify secret and revoke old grants before sharing it further. Ignore rules cannot remove credentials from old commits.

## Stat choices

| Stat | Available when | Definition / limitation |
| --- | --- | --- |
| Top tracks / artists | After authorization | Spotify affinity ranking, not playback counts |
| Ranking window | Immediately | Approximately 4 weeks, 6 months, or 1 year |
| Play count | After sync | Stored events in the selected window |
| Repeats | After sync | Stored plays minus distinct tracks |
| Estimated minutes | After consecutive plays | Gap between start timestamps, capped at track duration |
| Daily chart | After sync | UTC aggregates; absent days mean zero captured activity |
| Recent plays | After sync | Up to 20 most recent stored events |
| Estimated skips | After consecutive plays | Gap under 30 seconds or under 25% of track duration |
| Export | After sync | Daily stats using the original last-30-days contract |

The [top-items API](https://developer.spotify.com/documentation/web-api/reference/get-users-top-artists-and-tracks) supports these ranking windows and up to 50 results per request. The [recently-played API](https://developer.spotify.com/documentation/web-api/reference/get-recently-played) provides timestamped entries, up to 50 per page; this is not a complete streaming-history export.

Gaps can include pauses or playback the collector missed. An inferred skip does not prove the listener pressed skip. The newest event remains unestimated until another is captured. Changing ranking windows does not create tracked history retroactively.

Popularity scores, exact listening totals, audio-feature/mood graphs, lifetime totals and recommendations are outside this version. New development apps cannot rely on all older Spotify fields/endpoints. [Spotify's development-mode changes](https://developer.spotify.com/documentation/web-api/tutorials/february-2026-migration-guide).

## Deployment

Vite's output is copied into Spring Boot static resources during the multi-stage Docker build. Spring serves the dashboard and authenticated APIs on one origin. PostgreSQL remains persistent, with Flyway owning the unchanged schema.

The public demo uses fictional fixtures and does not write to the database. Failed live requests show errors rather than silently substituting sample figures.
