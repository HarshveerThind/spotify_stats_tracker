# track.stack frontend

React 18 and Vite, served by Spring Boot in production. The dashboard includes a clearly labelled fictional demo, Spotify affinity rankings, captured listening totals, charts, recent plays, and estimated skip patterns. The Estimated skips panel is always visible; Customize controls the daily activity chart and recent plays.

The visual theme uses neon green, near-black backgrounds, square borders, Silkscreen pixel headings and IBM Plex Mono text. Fonts are bundled locally in `public/fonts/` with their SIL Open Font Licenses, so visitors do not need a Google Fonts connection.

## Development

Use Node 22 or newer.

```bash
npm ci
npm run dev
```

Open http://127.0.0.1:5173. Vite proxies API requests and Spotify login to the backend at http://127.0.0.1:5000. See the root README for backend and Spotify settings. The demo remains usable without a backend.

```bash
npm run build
```

The root Dockerfile builds this app and packages `dist/` into the Spring Boot JAR. Production requests use the same origin; no frontend API URL or client secret is required.

## Layout

- `src/App.jsx`: page composition and dashboard controls
- `src/components/`: reusable layout, rankings, charts, and recent history
- `src/hooks/`: session/data loading and optional widget preferences
- `src/lib/api.js`: session requests, CSRF handling, safe Spotify links
- `src/data/demo.js`: fictional, locally generated demo content
- `src/index.css`, `src/App.css`: accessible responsive green/black styling

The 7/30/90-day selector applies to captured history. Spotify's ranking period is a separate selector. Recent plays always show the latest captured items. CSV export covers the last 30 days. History durations and skip patterns are estimates, not measurements from Spotify.
