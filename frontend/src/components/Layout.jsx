import Icon from "./Icon";

export function Sidebar({ demo, user, logout, busy, view }) {
  return (
    <aside className="sidebar">
      <a className="brand" href="#overview">
        <span className="brand-icon">
          <Icon name="wave" size={25} />
        </span>
        track<span className="brand-dot">.</span>stack
      </a>
      <div className="sidebar-body">
        <div className="nav-label">YOUR SPACE</div>
        <nav aria-label="Main navigation">
          <a
            className={`nav-link ${view === "overview" ? "active" : ""}`}
            href="#overview"
            aria-current={view === "overview" ? "page" : undefined}
          >
            <Icon name="grid" />
            Overview
          </a>
          <a
            className={`nav-link ${view === "daily" ? "active" : ""}`}
            href="#daily"
            aria-current={view === "daily" ? "page" : undefined}
          >
            <Icon name="calendar" />
            Daily stats
          </a>
          <a className="nav-link" href="#top">
            <Icon name="music" />
            Top rotation
          </a>
          <a className="nav-link" href="#about">
            <Icon name="info" />
            About your data
          </a>
        </nav>
        <div className="sidebar-note">
          <span className="small mono">
            LESS GUESSING.
            <br />
            MORE LISTENING.
          </span>
          <div className="mini-wave" aria-hidden="true">
            {[13, 24, 16, 36, 47, 29, 41, 55, 32, 44, 24, 14, 28, 19, 10].map(
              (height, i) => (
                <i key={i} style={{ height }} />
              ),
            )}
          </div>
          <p>
            Your music has a story.
            <br />
            Get to know it.
          </p>
        </div>
      </div>
      <div className="sidebar-bottom">
        <div className="profile-avatar">
          {demo ? "D" : (user?.displayName || "U").charAt(0)}
        </div>
        <div>
          <strong>
            {demo ? "Demo listener" : user?.displayName || "Spotify listener"}
          </strong>
          <span>
            {demo ? "Explore the possibilities" : "Spotify connected"}
          </span>
        </div>
        {user && (
          <button
            className="icon-button logout-button"
            aria-label="Sign out"
            title="Sign out"
            onClick={logout}
            disabled={busy}
          >
            <Icon name="logout" size={17} />
          </button>
        )}
      </div>
    </aside>
  );
}

export function Header({ demo, user, setMode, logout, busy, view }) {
  return (
    <header className="topbar">
      <div className="breadcrumb">
        <span>workspace</span>
        <span>/</span>
        <strong>{view === "daily" ? "daily" : "overview"}</strong>
      </div>
      <div className="header-actions">
        <span className={`status-pill ${demo ? "demo" : ""}`}>
          <span />
          {demo ? "DEMO MODE" : "CONNECTED"}
        </span>
        {user ? (
          <button
            className="button small-button secondary"
            onClick={() => setMode(demo ? "live" : "demo")}
          >
            {demo ? "My dashboard" : "Explore demo"}
          </button>
        ) : (
          <a className="button primary small-button" href="/login">
            <Icon name="spotify" size={17} />
            Connect Spotify
          </a>
        )}
        {user && (
          <button
            className="icon-button mobile-signout"
            aria-label="Sign out"
            title="Sign out"
            onClick={logout}
            disabled={busy}
          >
            <Icon name="logout" size={18} />
          </button>
        )}
      </div>
    </header>
  );
}

function Sparkline({ days, field, index }) {
  const values = days.slice(-14).map((day) => day[field] || 0);
  if (!values.length) return <span className="metric-placeholder">—</span>;
  const max = Math.max(...values, 1);
  return (
    <svg
      className={`sparkline sparkline-${index}`}
      viewBox="0 0 100 38"
      aria-hidden="true"
    >
      <polyline
        points={values
          .map(
            (value, i) =>
              `${(i * 100) / Math.max(values.length - 1, 1)},${35 - (value / max) * 28}`,
          )
          .join(" ")}
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
      />
    </svg>
  );
}

export function MetricCards({ summary, days, loading }) {
  const totals = summary?.totals;
  const metrics = [
    {
      label: "Listening time",
      value: totals?.minutes_listened,
      unit: "min",
      note: "Estimated from captured plays",
      icon: "clock",
      field: "minutes_listened",
    },
    {
      label: "Captured plays",
      value: totals?.plays,
      note: "Plays saved to your history",
      icon: "music",
    },
    {
      label: "Repeat plays",
      value: totals?.repeats,
      note: "Plays beyond a track’s first",
      icon: "repeat",
      field: "repeats",
    },
    {
      label: "Active days",
      value: totals ? days.length : null,
      note: "Days with captured listening",
      icon: "chart",
    },
  ];
  return (
    <section
      className="metrics"
      aria-label="Listening totals"
      aria-busy={loading}
    >
      {metrics.map((metric, index) => (
        <article className="metric-card" key={metric.label}>
          <div className="metric-label">
            {metric.label}
            <Icon name={metric.icon} size={17} />
          </div>
          <div className="metric-value">
            {loading ? (
              <span className="skeleton number-skeleton" />
            ) : (
              <>
                {metric.value == null ? "—" : metric.value.toLocaleString()}
                <span>{metric.unit}</span>
              </>
            )}
          </div>
          <div className="metric-bottom">
            <span>{metric.note}</span>
            {metric.field && (
              <Sparkline days={days} field={metric.field} index={index} />
            )}
          </div>
        </article>
      ))}
    </section>
  );
}

export function WidgetPicker({ widgets, toggle }) {
  return (
    <details className="widget-picker">
      <summary className="button secondary">
        <Icon name="sliders" size={16} />
        <span>Customize</span>
      </summary>
      <div className="widget-popover">
        <strong>Make it your dashboard</strong>
        <span className="muted small">Choose the extra insights you see.</span>
        {[
          ["activity", "Daily activity chart"],
          ["recent", "Recently played"],
        ].map(([key, label]) => (
          <label key={key}>
            <input
              type="checkbox"
              checked={widgets[key]}
              onChange={() => toggle(key)}
            />
            <span>{label}</span>
          </label>
        ))}
      </div>
    </details>
  );
}

export function EmptyState({
  children = "No listening data yet. Sync your recent plays to get started.",
}) {
  return (
    <div className="empty-state">
      <Icon name="wave" size={30} />
      <p>{children}</p>
    </div>
  );
}
