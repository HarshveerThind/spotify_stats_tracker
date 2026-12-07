import { useState } from "react";
import { EmptyState } from "./Layout";

const dateLabel = (value) =>
  new Date(value).toLocaleDateString(undefined, {
    month: "short",
    day: "numeric",
    timeZone: "UTC",
  });

export function ActivityChart({ days, loading, window }) {
  const [metric, setMetric] = useState("minutes_listened");
  const label =
    metric === "minutes_listened" ? "estimated minutes" : "repeat plays";
  const byDay = new Map(days.map((day) => [day.day.slice(0, 10), day]));
  const today = new Date();
  const timeline = Array.from({ length: parseInt(window) }, (_, i) => {
    const day = new Date(
      Date.UTC(
        today.getUTCFullYear(),
        today.getUTCMonth(),
        today.getUTCDate() - parseInt(window) + i + 1,
      ),
    )
      .toISOString()
      .slice(0, 10);
    return {
      day,
      value: byDay.get(day)?.[metric] || 0,
      captured: byDay.has(day),
    };
  });
  const maximum = Math.max(...timeline.map((day) => day.value), 1);
  const ceiling = Math.ceil(maximum / 4) * 4;
  const total = timeline.reduce((sum, day) => sum + day.value, 0);
  return (
    <section className="panel activity-panel" aria-busy={loading}>
      <div className="panel-header">
        <div>
          <h3>Daily activity</h3>
          <p>Your rhythm, one day at a time.</p>
        </div>
        <label className="compact-select">
          <span className="sr-only">Daily activity metric</span>
          <select
            value={metric}
            onChange={(event) => setMetric(event.target.value)}
          >
            <option value="minutes_listened">Minutes</option>
            <option value="repeats">Repeats</option>
          </select>
        </label>
      </div>
      {loading ? (
        <div className="chart-skeleton skeleton" />
      ) : !days.length ? (
        <EmptyState />
      ) : (
        <>
          <div className="chart-total">
            {total.toLocaleString()}{" "}
            <span>
              {label}{" "}
              <span className="muted">/ last {parseInt(window)} days</span>
            </span>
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
                aria-label={`Daily ${label} in UTC. ${total} total. Exact values are available in the data table below.`}
              >
                {timeline.map((day, i) => (
                  <div
                    key={day.day}
                    className={`chart-bar ${i === timeline.length - 1 ? "last" : ""}`}
                    style={{ height: `${(day.value / ceiling) * 100}%` }}
                    title={`${dateLabel(day.day)}: ${day.value} ${label}${day.captured ? "" : " (no captured plays)"}`}
                  />
                ))}
              </div>
            </div>
          </div>
          <div className="x-axis">
            {[
              0,
              Math.floor(timeline.length / 3),
              Math.floor((timeline.length * 2) / 3),
              timeline.length - 1,
            ].map((i) => (
              <span key={i}>{dateLabel(timeline[i].day)}</span>
            ))}
          </div>
          <details className="chart-data">
            <summary>
              View daily values <span>UTC</span>
            </summary>
            <div className="chart-table-scroll">
              <table>
                <caption className="sr-only">
                  Daily captured listening activity
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Date (UTC)</th>
                    <th scope="col">{label}</th>
                  </tr>
                </thead>
                <tbody>
                  {timeline.map((day) => (
                    <tr key={day.day}>
                      <th scope="row">{day.day}</th>
                      <td>
                        {day.value}
                        {!day.captured && " · no captured plays"}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>
        </>
      )}
    </section>
  );
}

export function ArtistBreakdown({ artists, loading }) {
  const max = Math.max(...artists.map((artist) => artist.minutes), 1);
  return (
    <section className="panel artist-panel" aria-busy={loading}>
      <div className="panel-header">
        <div>
          <h3>Familiar company</h3>
          <p>Artists in your captured history.</p>
        </div>
        <span className="tiny-tag">TOP 5</span>
      </div>
      {loading ? (
        <div className="chart-skeleton skeleton" />
      ) : !artists.length ? (
        <EmptyState />
      ) : (
        <div className="artist-breakdown">
          {artists.map((artist, index) => (
            <div className="artist-row" key={artist.artist_id || artist.name}>
              <span className="artist-number">
                {String(index + 1).padStart(2, "0")}
              </span>
              <div className="artist-bar-info">
                <div>
                  <strong>{artist.name}</strong>
                  <span>
                    {artist.minutes.toLocaleString()} <small>min</small>
                  </span>
                </div>
                <div className="artist-bar-track">
                  <div
                    style={{
                      width: `${(artist.minutes / max) * 100}%`,
                      opacity: 1 - index * 0.15,
                    }}
                  />
                </div>
              </div>
            </div>
          ))}
          <div className="chart-footnote">
            Ranked by estimated listening time
          </div>
        </div>
      )}
    </section>
  );
}
