import { useState } from "react";
import Icon from "./components/Icon";
import {
  Sidebar,
  Header,
  MetricCards,
  WidgetPicker,
} from "./components/Layout";
import { ActivityChart, ArtistBreakdown } from "./components/Charts";
import { TopItems, RecentPlays, SkipPatterns } from "./components/Listening";
import DailyStats from "./components/Daily";
import { useDashboard, useView, useWidgets } from "./hooks/useDashboard";
import { apiPost } from "./lib/api";
import "./App.css";

export default function App() {
  const [range, setRange] = useState("short_term");
  const [type, setType] = useState("tracks");
  const [window, setWindow] = useState("30d");
  const [limit, setLimit] = useState(10);
  const [widgets, toggleWidget] = useWidgets();
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const {
    user,
    mode,
    setMode,
    data,
    loading,
    topLoading,
    errors,
    reload,
    sessionError,
    syncing,
    syncRecent,
    syncMessage,
    lastCheckedAt,
    revision,
  } = useDashboard({ range, type, window });
  const demo = mode === "demo";
  const view = useView();
  const daily = view === "daily";

  async function sync() {
    setNotice("");
    try {
      await syncRecent();
    } catch {
      // The shared sync message displays manual and automatic sync failures.
    }
  }

  async function logout() {
    setBusy(true);
    try {
      await apiPost("/logout");
      location.assign("/");
    } catch (error) {
      setNotice(error.message);
      setBusy(false);
    }
  }

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main">
        Skip to dashboard
      </a>
      <Sidebar
        demo={demo}
        user={user}
        logout={logout}
        busy={busy}
        view={view}
      />
      <div className="workspace">
        <Header
          demo={demo}
          user={user}
          setMode={setMode}
          logout={logout}
          busy={busy}
          view={view}
        />
        <main id="main">
          {demo && (
            <div className="demo-banner">
              <div className="banner-icon">
                <Icon name="terminal" />
              </div>
              <div>
                <strong>Explore the public demo — no login needed.</strong>
                <span>
                  {" "}
                  You’re viewing fictional listening data. Personal Spotify
                  stats are invite-only due to Spotify’s app access
                  restrictions.
                </span>
              </div>
              <a href="/login">
                Invited? Connect Spotify <Icon name="spotify" size={18} />
              </a>
            </div>
          )}
          {!daily && (
            <section className="page-heading" id="overview">
              <div>
                <div className="eyebrow">
                  <span className="prompt">~/</span> YOUR PERSONAL LISTENING
                  SPACE
                </div>
                <h1>
                  Your listening,
                  <br />
                  <span>decoded.</span>
                </h1>
                <p>
                  The tracks that stick. The artists you return to.
                  <br className="desktop-break" /> A little more insight into
                  your soundtrack.
                </p>
              </div>
              <div className="hero-terminal" aria-hidden="true">
                <div className="terminal-title">
                  <span>~/your-soundtrack</span>
                  <span>[ _ ]</span>
                </div>
                <div className="terminal-content">
                  <div className="terminal-command">
                    <span>&gt;</span> music.decode()
                  </div>
                  <div className="terminal-equalizer">
                    {[3, 5, 4, 7, 9, 6, 4, 8, 11, 9, 6, 8, 5, 3, 6, 4].map(
                      (height, index) => (
                        <div className="equalizer-column" key={index}>
                          {Array.from({ length: height }, (_, block) => (
                            <i key={block} />
                          ))}
                        </div>
                      ),
                    )}
                  </div>
                  <div className="terminal-footer">
                    <span>YOUR TASTE. YOUR SIGNAL.</span>
                    <span className="terminal-cursor" />
                  </div>
                </div>
              </div>
            </section>
          )}
          {sessionError && (
            <div className="notice" role="status">
              {sessionError}
            </div>
          )}
          {new URLSearchParams(location.search).has("auth_error") && (
            <div className="notice error" role="alert">
              Spotify connection didn’t finish. Check your app settings or try
              connecting again.
            </div>
          )}
          {(notice || (!demo && syncMessage)) && (
            <div className="notice" role="status">
              {notice || syncMessage}
            </div>
          )}
          {errors.length > 0 && (
            <div className="notice error" role="alert">
              <div>
                {errors.join(" ")}{" "}
                <a className="text-button" href="/login">
                  Reconnect Spotify
                </a>
              </div>
              <button className="text-button" onClick={reload}>
                Retry
              </button>
            </div>
          )}
          {daily ? (
            <DailyStats demo={demo} refreshKey={revision} />
          ) : (
            <>
              <div className="section-toolbar">
                <div>
                  <h2>Your listening snapshot</h2>
                  <span className="muted small">
                    {demo ? "Sample history" : "Captured history"} · durations
                    and skips are estimates
                  </span>
                  {!demo && (
                    <p className="sync-status muted small">
                      {syncing
                        ? "Checking Spotify…"
                        : lastCheckedAt
                          ? `Spotify checked at ${lastCheckedAt.toLocaleTimeString()}.`
                          : "Waiting to check Spotify."}
                      <br />
                      {data.recent[0]?.played_at
                        ? `Latest captured play: ${new Date(data.recent[0].played_at).toLocaleString()}.`
                        : "No plays captured yet."}
                      <br />
                      Background sync: every 15 minutes. Page refresh: every
                      minute.
                    </p>
                  )}
                </div>
                <div className="toolbar-actions">
                  <label className="sr-only" htmlFor="history-window">
                    Captured history window
                  </label>
                  <select
                    id="history-window"
                    value={window}
                    onChange={(event) => setWindow(event.target.value)}
                  >
                    <option value="7d">Last 7 days</option>
                    <option value="30d">Last 30 days</option>
                    <option value="90d">Last 90 days</option>
                  </select>
                  {!demo && (
                    <button
                      className="button secondary"
                      onClick={sync}
                      disabled={busy || syncing || loading}
                    >
                      <Icon name="refresh" size={16} />
                      {syncing ? "Syncing…" : "Sync now"}
                    </button>
                  )}
                  <WidgetPicker widgets={widgets} toggle={toggleWidget} />
                </div>
              </div>
              <MetricCards
                summary={data.summary}
                days={data.days}
                loading={loading}
              />
              <div className="insights-grid">
                {widgets.activity && (
                  <ActivityChart
                    days={data.days}
                    loading={loading}
                    window={window}
                  />
                )}
                <ArtistBreakdown
                  artists={data.summary?.top_artists || []}
                  loading={loading}
                />
              </div>
              <TopItems
                items={data.top}
                type={type}
                setType={setType}
                range={range}
                setRange={setRange}
                limit={limit}
                setLimit={setLimit}
                loading={topLoading}
                demo={demo}
              />
              <div className="details-grid">
                {widgets.recent && (
                  <RecentPlays items={data.recent} loading={loading} />
                )}
                <SkipPatterns items={data.skips} loading={loading} />
              </div>
            </>
          )}
          <section className="data-note" id="about">
            <Icon name="info" size={20} />
            <div>
              <h3>A snapshot, with context.</h3>
              <p>
                Top tracks and artists are Spotify’s affinity rankings, not play
                counts. History charts include only plays this app has captured.
                Listening time and skips are inferred from gaps between plays,
                so pauses and missing history can affect them. Spotify does not
                provide your complete lifetime listening history here.
              </p>
              <div className="note-links">
                <a
                  href="https://developer.spotify.com/documentation/web-api/reference/get-users-top-artists-and-tracks"
                  target="_blank"
                  rel="noreferrer"
                >
                  How Spotify rankings work
                </a>
                {!demo && (
                  <a href="/api/export/last30.csv" download>
                    <Icon name="download" size={14} /> Export last 30 days
                  </a>
                )}
              </div>
            </div>
          </section>
          <footer>
            <span className="footer-brand">
              track<span>.</span>stack
            </span>
            <span>Built with Spring Boot. Powered by your taste.</span>
            <a href="https://www.spotify.com" target="_blank" rel="noreferrer">
              <Icon name="spotify" size={16} /> Spotify data
            </a>
          </footer>
        </main>
      </div>
    </div>
  );
}
