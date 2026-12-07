import { useState } from "react";
import Icon from "./Icon";
import { EmptyState } from "./Layout";
import { spotifyLink } from "../lib/api";

function Artwork({ item, index, round = false }) {
  const [failed, setFailed] = useState(false);
  return (
    <span className={`artwork artwork-${index % 6} ${round ? "round" : ""}`}>
      {item.imageUrl && !failed ? (
        <img
          src={item.imageUrl}
          alt=""
          loading="lazy"
          onError={() => setFailed(true)}
        />
      ) : (
        <span aria-hidden="true">
          <Icon name={round ? "wave" : "music"} size={22} />
        </span>
      )}
    </span>
  );
}

function duration(value) {
  if (value == null) return "—";
  const seconds = Math.floor(value / 1000);
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")}`;
}

export function TopItems({
  items,
  type,
  setType,
  range,
  setRange,
  limit,
  setLimit,
  loading,
  demo,
}) {
  return (
    <section className="panel top-panel" id="top" aria-busy={loading}>
      <div className="panel-header top-heading">
        <div>
          <span className="eyebrow">YOUR HEAVY ROTATION</span>
          <h3>The ones you come back to.</h3>
          <p>
            {demo
              ? "Fictional sample rankings"
              : "Your Spotify affinity rankings"}{" "}
            · {type === "tracks" ? "tracks" : "artists"}
          </p>
        </div>
        <div className="top-controls">
          <div className="segmented" aria-label="Ranking type">
            <button
              className={type === "tracks" ? "selected" : ""}
              aria-pressed={type === "tracks"}
              onClick={() => setType("tracks")}
            >
              Tracks
            </button>
            <button
              className={type === "artists" ? "selected" : ""}
              aria-pressed={type === "artists"}
              onClick={() => setType("artists")}
            >
              Artists
            </button>
          </div>
          <label>
            <span className="sr-only">Spotify ranking period</span>
            <select
              value={range}
              onChange={(event) => setRange(event.target.value)}
            >
              <option value="short_term">Last 4 weeks</option>
              <option value="medium_term">Last 6 months</option>
              <option value="long_term">About 1 year</option>
            </select>
          </label>
        </div>
      </div>
      {loading ? (
        <div className="loading-list">
          {[0, 1, 2, 3, 4].map((i) => (
            <div className="skeleton" key={i} />
          ))}
        </div>
      ) : !items.length ? (
        <EmptyState>
          Spotify hasn’t returned any rankings yet. Listen a little longer, then
          try again.
        </EmptyState>
      ) : (
        <>
          <div className="track-table-wrap">
            <table className="track-table">
              <thead>
                <tr>
                  <th scope="col" className="rank-column">
                    #
                  </th>
                  <th scope="col">
                    {type === "tracks" ? "TRACK / ARTIST" : "ARTIST"}
                  </th>
                  <th scope="col" className="album-column">
                    {type === "tracks" ? "ALBUM" : "ON SPOTIFY"}
                  </th>
                  <th scope="col" className="duration-column">
                    {type === "tracks" ? "LENGTH" : ""}
                  </th>
                  <th scope="col">
                    <span className="sr-only">Spotify link</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {items.slice(0, limit).map((item, index) => {
                  const url = spotifyLink(item.spotifyUrl);
                  const title = (
                    <>
                      <Artwork
                        item={item}
                        index={index}
                        round={type === "artists"}
                      />
                      <span className="track-title">
                        <strong>{item.name}</strong>
                        {type === "tracks" && (
                          <span>{item.artists || "Unknown artist"}</span>
                        )}
                      </span>
                    </>
                  );
                  return (
                    <tr key={item.id || index}>
                      <td
                        className={`rank-column ${index < 3 ? "top-rank" : ""}`}
                      >
                        {String(index + 1).padStart(2, "0")}
                      </td>
                      <td>
                        {url ? (
                          <a
                            className="track-identity"
                            href={url}
                            target="_blank"
                            rel="noreferrer"
                          >
                            {title}
                          </a>
                        ) : (
                          <div className="track-identity">{title}</div>
                        )}
                      </td>
                      <td className="album-column">
                        {type === "tracks"
                          ? item.album || "—"
                          : demo
                            ? "Sample artist"
                            : "Artist profile"}
                      </td>
                      <td className="duration-column">
                        {type === "tracks" ? duration(item.durationMs) : ""}
                      </td>
                      <td className="track-link">
                        {url && (
                          <a
                            href={url}
                            target="_blank"
                            rel="noreferrer"
                            aria-label={`Open ${item.name} in Spotify`}
                          >
                            <Icon name="spotify" size={19} />
                          </a>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <div className="table-footer">
            <span>
              Showing {Math.min(limit, items.length)} of {items.length} {type}
            </span>
            <label>
              Show{" "}
              <select
                value={limit}
                onChange={(event) => setLimit(Number(event.target.value))}
              >
                <option value={10}>10</option>
                <option value={25}>25</option>
                <option value={50}>50</option>
              </select>
            </label>
          </div>
        </>
      )}
    </section>
  );
}

export function RecentPlays({ items, loading }) {
  return (
    <section className="panel recent-panel" aria-busy={loading}>
      <div className="panel-header">
        <div>
          <h3>Fresh in your history</h3>
          <p>Your latest captured plays, across all dates.</p>
        </div>
        <Icon name="clock" size={18} />
      </div>
      {loading ? (
        <div className="chart-skeleton skeleton" />
      ) : !items.length ? (
        <EmptyState />
      ) : (
        <div className="recent-list">
          {items.slice(0, 8).map((item, index) => (
            <div className="recent-row" key={`${item.played_at}-${index}`}>
              <span className="recent-mark">
                <Icon name="music" size={17} />
              </span>
              <div>
                <strong>{item.title}</strong>
                <span>{item.artist}</span>
              </div>
              <time
                dateTime={item.played_at}
                title={new Date(item.played_at).toLocaleString()}
              >
                {new Date(item.played_at).toLocaleDateString(undefined, {
                  month: "short",
                  day: "numeric",
                })}
                <span>
                  {new Date(item.played_at).toLocaleTimeString(undefined, {
                    hour: "numeric",
                    minute: "2-digit",
                  })}
                </span>
              </time>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}

export function SkipPatterns({ items, loading }) {
  const skipped = items.filter((item) => item.skips > 0);
  return (
    <section className="panel skip-panel" aria-busy={loading}>
      <div className="panel-header">
        <div>
          <h3>Not always the mood</h3>
          <p>Estimated skips in your selected history window.</p>
        </div>
        <span className="tiny-tag">ESTIMATE</span>
      </div>
      {loading ? (
        <div className="chart-skeleton skeleton" />
      ) : !skipped.length ? (
        <EmptyState>No estimated skips in this window.</EmptyState>
      ) : (
        <div className="skip-list">
          {skipped.slice(0, 5).map((item) => (
            <div className="skip-row" key={item.track_id}>
              <div>
                <strong>{item.title}</strong>
                <span>{item.artist}</span>
              </div>
              <div>
                <strong>{Math.round(item.skip_rate * 100)}%</strong>
                <span>
                  {item.skips} of {item.plays} plays
                </span>
              </div>
            </div>
          ))}
        </div>
      )}
      <p className="skip-note">
        Short gaps between plays suggest skips. This is an estimate, not a skip
        count from Spotify.
      </p>
    </section>
  );
}
