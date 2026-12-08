import { useEffect, useMemo, useState } from "react";
import Icon from "./Icon";
import { EmptyState } from "./Layout";
import { apiGet } from "../lib/api";
import { demoDay, localDate } from "../data/demo";

const timezone = Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC";

function shiftDate(date, days) {
  const [y, m, d] = date.split("-").map(Number);
  return new Date(Date.UTC(y, m - 1, d + days)).toISOString().slice(0, 10);
}

function longDate(date) {
  return new Date(`${date}T00:00:00Z`).toLocaleDateString(undefined, {
    weekday: "long",
    month: "long",
    day: "numeric",
    year: "numeric",
    timeZone: "UTC",
  });
}

const clock = (value) =>
  value
    ? new Date(value).toLocaleTimeString(undefined, {
        hour: "numeric",
        minute: "2-digit",
        timeZone: timezone,
      })
    : "—";

const hourLabel = (hour) =>
  new Date(Date.UTC(2000, 0, 1, hour)).toLocaleTimeString(undefined, {
    hour: "numeric",
    timeZone: "UTC",
  });

function useDay(date, demo, refreshKey) {
  const [state, setState] = useState({ data: null, error: "", loading: false });
  const demoData = useMemo(
    () => (demo ? demoDay(date, timezone) : null),
    [date, demo],
  );
  useEffect(() => {
    if (demo) return;
    const controller = new AbortController();
    setState((previous) => ({
      // Keep the current numbers on screen during a background refresh of the same day.
      data: previous.data?.date === date ? previous.data : null,
      error: "",
      loading: previous.data?.date !== date,
    }));
    apiGet(
      `/api/day?date=${date}&tz=${encodeURIComponent(timezone)}`,
      controller.signal,
    )
      .then((data) => setState({ data, error: "", loading: false }))
      .catch((error) => {
        if (error.name !== "AbortError")
          setState({ data: null, error: error.message, loading: false });
      });
    return () => controller.abort();
  }, [date, demo, refreshKey]);
  return demo ? { data: demoData, error: "", loading: false } : state;
}

function Change({ now, before, unit }) {
  if (!before && !now) return <span>Same as the day before</span>;
  if (!before) return <span>None the day before</span>;
  const diff = now - before;
  const percent = Math.round((diff / before) * 100);
  return (
    <span className={diff >= 0 ? "delta up" : "delta down"}>
      {diff >= 0 ? "▲" : "▼"} {Math.abs(diff).toLocaleString()} {unit} (
      {percent >= 0 ? "+" : ""}
      {percent}%) vs day before
    </span>
  );
}

function HourChart({ hours }) {
  const [metric, setMetric] = useState("minutes");
  const max = Math.max(...hours.map((hour) => hour[metric]), 1);
  const ceiling = Math.ceil(max / 4) * 4;
  const peak = hours.reduce((best, hour) =>
    hour[metric] > best[metric] ? hour : best,
  );
  return (
    <section className="panel activity-panel">
      <div className="panel-header">
        <div>
          <h3>Hour by hour</h3>
          <p>
            {peak[metric] > 0
              ? `Peak hour: ${hourLabel(peak.hour)} · ${peak[metric]} ${metric === "minutes" ? "min" : "plays"}`
              : "No captured listening on this day."}
          </p>
        </div>
        <label className="compact-select">
          <span className="sr-only">Hourly metric</span>
          <select
            value={metric}
            onChange={(event) => setMetric(event.target.value)}
          >
            <option value="minutes">Minutes</option>
            <option value="plays">Plays</option>
          </select>
        </label>
      </div>
      <div className="chart-container">
        <div className="y-axis">
          {[ceiling, ceiling * 0.75, ceiling * 0.5, ceiling * 0.25, 0].map(
            (value) => (
              <span key={value}>{value}</span>
            ),
          )}
        </div>
        <div className="plot">
          <div className="chart-grid" aria-hidden="true">
            {[0, 1, 2, 3, 4].map((i) => (
              <div key={i} />
            ))}
          </div>
          <div
            className="chart-bars"
            role="img"
            aria-label={`Listening ${metric} for each hour of the day. Peak at ${hourLabel(peak.hour)}.`}
          >
            {hours.map((hour) => (
              <div
                key={hour.hour}
                className={`chart-bar ${hour.hour === peak.hour && peak[metric] > 0 ? "last" : ""}`}
                style={{ height: `${(hour[metric] / ceiling) * 100}%` }}
                title={`${hourLabel(hour.hour)}: ${hour.minutes} min · ${hour.plays} plays`}
              />
            ))}
          </div>
        </div>
      </div>
      <div className="x-axis">
        {[0, 6, 12, 18, 23].map((hour) => (
          <span key={hour}>{hourLabel(hour)}</span>
        ))}
      </div>
    </section>
  );
}

function RankList({ title, subtitle, items, label }) {
  const max = Math.max(...items.map((item) => item.plays), 1);
  return (
    <section className="panel artist-panel">
      <div className="panel-header">
        <div>
          <h3>{title}</h3>
          <p>{subtitle}</p>
        </div>
        <span className="tiny-tag">TOP 5</span>
      </div>
      {!items.length ? (
        <EmptyState>Nothing captured on this day.</EmptyState>
      ) : (
        <div className="artist-breakdown">
          {items.map((item, index) => (
            <div className="artist-row" key={`${label(item)}-${index}`}>
              <span className="artist-number">
                {String(index + 1).padStart(2, "0")}
              </span>
              <div className="artist-bar-info">
                <div>
                  <strong>
                    {label(item)}
                    {item.artist && (
                      <span className="muted small"> · {item.artist}</span>
                    )}
                  </strong>
                  <span>
                    {item.plays}{" "}
                    <small>{item.plays === 1 ? "play" : "plays"}</small>
                  </span>
                </div>
                <div className="artist-bar-track">
                  <div
                    style={{
                      width: `${(item.plays / max) * 100}%`,
                      opacity: 1 - index * 0.15,
                    }}
                  />
                </div>
              </div>
            </div>
          ))}
          <div className="chart-footnote">
            Ranked by captured plays, then estimated minutes
          </div>
        </div>
      )}
    </section>
  );
}

function Timeline({ plays }) {
  return (
    <section className="panel recent-panel day-timeline">
      <div className="panel-header">
        <div>
          <h3>The day, play by play</h3>
          <p>Every captured play, newest first.</p>
        </div>
        <span className="tiny-tag">{plays.length} PLAYS</span>
      </div>
      {!plays.length ? (
        <EmptyState>No plays were captured on this day.</EmptyState>
      ) : (
        <div className="recent-list">
          {plays.map((play, index) => (
            <div className="recent-row" key={`${play.played_at}-${index}`}>
              <span className="recent-mark">
                <Icon name="music" size={17} />
              </span>
              <div>
                <strong>{play.title}</strong>
                <span>
                  {play.artist}
                  {play.is_skip && " · likely skipped"}
                </span>
              </div>
              <time dateTime={play.played_at}>{clock(play.played_at)}</time>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

export default function DailyStats({ demo, refreshKey }) {
  const today = localDate(new Date(), timezone);
  const [date, setDate] = useState(today);
  const { data, error, loading } = useDay(date, demo, refreshKey);
  const totals = data?.totals;
  const previous = data?.previous_day;

  const metrics = [
    {
      label: "Listening time",
      value: totals?.minutes_listened,
      unit: "min",
      icon: "clock",
      note: previous && (
        <Change
          now={totals.minutes_listened}
          before={previous.minutes_listened}
          unit="min"
        />
      ),
    },
    {
      label: "Captured plays",
      value: totals?.plays,
      icon: "music",
      note: previous && (
        <Change now={totals.plays} before={previous.plays} unit="plays" />
      ),
    },
    {
      label: "Variety",
      value: totals?.distinct_tracks,
      unit: "tracks",
      icon: "wave",
      note: totals && (
        <span>
          {totals.distinct_artists} artists · {totals.repeats} repeats
        </span>
      ),
    },
    {
      label: "Listening window",
      value: data?.first_play ? clock(data.first_play) : null,
      icon: "chart",
      note: (
        <span>
          {data?.last_play
            ? `Last play ${clock(data.last_play)} · ${totals.skips} est. skips`
            : "First and last captured play"}
        </span>
      ),
    },
  ];

  return (
    <>
      <div className="section-toolbar" id="daily">
        <div>
          <h2>{date === today ? "Today" : longDate(date)}</h2>
          <span className="muted small">
            {date === today ? `${longDate(date)} · ` : ""}
            {demo ? "Sample history" : "Captured history"} · {timezone} ·
            durations and skips are estimates
          </span>
        </div>
        <div className="toolbar-actions day-picker">
          <button
            className="button secondary"
            onClick={() => setDate(shiftDate(date, -1))}
            aria-label="Previous day"
          >
            ←
          </button>
          <label className="sr-only" htmlFor="day-input">
            Day
          </label>
          <input
            id="day-input"
            type="date"
            value={date}
            max={today}
            onChange={(event) =>
              event.target.value && setDate(event.target.value)
            }
          />
          <button
            className="button secondary"
            onClick={() => setDate(shiftDate(date, 1))}
            disabled={date >= today}
            aria-label="Next day"
          >
            →
          </button>
          {date !== today && (
            <button className="button secondary" onClick={() => setDate(today)}>
              Today
            </button>
          )}
        </div>
      </div>
      {error && (
        <div className="notice error" role="alert">
          Daily stats: {error}
        </div>
      )}
      <section
        className="metrics"
        aria-label="Daily totals"
        aria-busy={loading}
      >
        {metrics.map((metric) => (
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
                  {metric.unit && <span>{metric.unit}</span>}
                </>
              )}
            </div>
            <div className="metric-bottom">{!loading && metric.note}</div>
          </article>
        ))}
      </section>
      {loading || !data ? (
        <div className="insights-grid">
          <div className="panel">
            <div className="chart-skeleton skeleton" />
          </div>
        </div>
      ) : (
        <>
          <div className="insights-grid">
            <HourChart hours={data.hours} />
            <RankList
              title="Artists of the day"
              subtitle="Who you played most."
              items={data.top_artists}
              label={(item) => item.name}
            />
          </div>
          <div className="details-grid">
            <RankList
              title="Tracks of the day"
              subtitle="What you kept coming back to."
              items={data.top_tracks}
              label={(item) => item.title}
            />
            <Timeline plays={data.plays} />
          </div>
        </>
      )}
    </>
  );
}
