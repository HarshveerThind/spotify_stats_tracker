export const names = [
  "Midnight Signal",
  "Soft Focus",
  "After the Rain",
  "Blue Hour",
  "Parallel Lines",
  "Low Orbit",
  "Late Checkout",
  "Nothing to Prove",
  "Quiet Company",
  "Green Light",
  "Window Seat",
  "Still Here",
  "Northbound",
  "Slow Motion",
  "Back to You",
  "Daybreak",
  "Electric Bloom",
  "Stay Awhile",
  "Moonlight Drive",
  "Open Water",
  "Half Past",
  "Night Shift",
  "Velvet Sky",
  "Golden Static",
  "Lost in Transit",
  "Between Stations",
  "Paper Planes",
  "Side Streets",
  "Off the Grid",
  "Distant Light",
  "Cloud Nine",
  "Morning Loop",
  "Into the Blue",
  "Warm Front",
  "Night Garden",
  "A Little Longer",
  "No Rush",
  "Second Nature",
  "Take the Scenic Route",
  "Quiet Hours",
  "In the Air",
  "Sunday Service",
  "Little Things",
  "Meet Me There",
  "Night Vision",
  "Falling Into Place",
  "Summer Tape",
  "Daydream FM",
  "Soft Landing",
  "Home Again",
];
export const artistNames = [
  "Aster Lane",
  "MONO / MONO",
  "The Night Archive",
  "June Theory",
  "Niko West",
  "Still Current",
  "Lowlight",
  "Mira Sol",
  "Pacific Room",
  "Solstice Club",
];
export const albumNames = [
  "Signals After Dark",
  "A Place to Land",
  "Nothing Stays Still",
  "A Different Kind of Blue",
  "Out of Office",
];
export function demoDashboard({ range, type, window }) {
  const dayCount = Number.parseInt(window);
  const today = new Date();
  const days = Array.from({ length: dayCount }, (_, index) => {
    const date = new Date(
      Date.UTC(
        today.getUTCFullYear(),
        today.getUTCMonth(),
        today.getUTCDate() - dayCount + index + 1,
      ),
    );
    const seed = Math.floor(date.getTime() / 86400000);
    return {
      day: date.toISOString(),
      minutes_listened: 35 + ((seed * 37) % 171),
      repeats: 3 + ((seed * 7) % 16),
      skips: seed % 7,
    };
  });
  const minutes = days.reduce((sum, day) => sum + day.minutes_listened, 0);
  const offset = range === "medium_term" ? 7 : range === "long_term" ? 16 : 0;
  const top = Array.from(
    { length: type === "tracks" ? 50 : 10 },
    (_, index) => {
      const i =
        (index + offset) %
        (type === "tracks" ? names.length : artistNames.length);
      return {
        id: `demo-${type}-${i}`,
        name: type === "tracks" ? names[i] : artistNames[i],
        artists: artistNames[i % 10],
        album: albumNames[i % 5],
        durationMs: 180000 + ((i * 1927) % 90000),
        genres: [],
        imageUrl: null,
        spotifyUrl: null,
      };
    },
  );
  return {
    top,
    days,
    summary: {
      totals: {
        minutes_listened: minutes,
        plays: Math.round(minutes / 3.2),
        repeats: days.reduce((sum, day) => sum + day.repeats, 0),
        skips: days.reduce((sum, day) => sum + day.skips, 0),
      },
      top_artists: artistNames
        .slice(0, 5)
        .map((name, i) => ({
          name,
          artist_id: `demo-${i}`,
          minutes: Math.round(minutes * [0.28, 0.21, 0.17, 0.13, 0.09][i]),
        })),
    },
    recent: names
      .slice(0, 7)
      .map((title, i) => ({
        title,
        artist: artistNames[i],
        album: albumNames[i % 5],
        played_at: new Date(
          today.getTime() - (i * 29 + 12) * 60000,
        ).toISOString(),
        elapsed_ms: i === 0 ? null : 197000 + i * 3000,
        is_skip: i === 0 ? null : false,
      })),
    skips: names
      .slice(12, 16)
      .map((title, i) => ({
        title,
        artist: artistNames[i + 2],
        track_id: `demo-skip-${i}`,
        plays: 12 + i * 3,
        skips: 4 - i,
        skip_rate: (4 - i) / (12 + i * 3),
        minutes: 20 + i * 4,
      })),
  };
}

/** Deterministic fictional listening for one local calendar day (YYYY-MM-DD). */
export function demoDay(date, timezone) {
  const seed = Math.floor(Date.parse(`${date}T00:00:00Z`) / 86400000);
  const today = localDate(new Date(), timezone);
  if (date > today) return emptyDay(date, timezone);
  const rand = mulberry(seed);
  const nowHour = date === today ? new Date().getHours() : 24;
  const plays = [];
  // A morning, an afternoon and an evening session, each of a few tracks.
  for (const [startHour, count] of [
    [7 + (seed % 3), 4 + (seed % 5)],
    [13 + (seed % 2), 3 + ((seed * 3) % 6)],
    [19 + (seed % 3), 6 + ((seed * 5) % 9)],
  ]) {
    let minute = Math.floor(rand() * 40);
    for (let i = 0; i < count; i++) {
      const hour = startHour + Math.floor(minute / 60);
      if (hour >= nowHour || hour > 23) break;
      const track = Math.floor(rand() * 18);
      const skipped = rand() < 0.12;
      const elapsed = skipped ? 12000 + Math.floor(rand() * 15000) : 160000 + Math.floor(rand() * 80000);
      plays.push({
        hour,
        played_at: `${date}T${String(hour).padStart(2, "0")}:${String(minute % 60).padStart(2, "0")}:00`,
        title: names[track],
        artist: artistNames[track % 10],
        album: albumNames[track % 5],
        elapsed_ms: elapsed,
        is_skip: skipped,
        track,
      });
      minute += Math.ceil(elapsed / 60000) + 1;
    }
  }
  if (!plays.length) return emptyDay(date, timezone);
  plays.at(-1).elapsed_ms = null;
  plays.at(-1).is_skip = null;

  const hours = Array.from({ length: 24 }, (_, hour) => ({ hour, plays: 0, minutes: 0 }));
  const tracks = new Map();
  const artists = new Map();
  let ms = 0;
  for (const play of plays) {
    const elapsed = play.elapsed_ms || 0;
    ms += elapsed;
    hours[play.hour].plays++;
    hours[play.hour].minutes += elapsed / 60000;
    tally(tracks, play.title, { title: play.title, artist: play.artist }, elapsed);
    tally(artists, play.artist, { name: play.artist }, elapsed);
  }
  hours.forEach((hour) => (hour.minutes = Math.floor(hour.minutes)));
  const prevSeed = seed - 1;
  return {
    date,
    timezone,
    totals: {
      minutes_listened: Math.floor(ms / 60000),
      plays: plays.length,
      skips: plays.filter((play) => play.is_skip).length,
      repeats: plays.length - tracks.size,
      distinct_tracks: tracks.size,
      distinct_artists: artists.size,
    },
    previous_day: {
      minutes_listened: 35 + ((prevSeed * 37) % 120),
      plays: 10 + (prevSeed % 12),
    },
    first_play: plays[0].played_at,
    last_play: plays.at(-1).played_at,
    hours,
    top_tracks: ranked(tracks).map((t, i) => ({ track_id: `demo-day-${i}`, ...t })),
    top_artists: ranked(artists).map((a, i) => ({ artist_id: `demo-day-a${i}`, ...a })),
    plays: plays
      .reverse()
      .map((play) => ({
        played_at: play.played_at,
        title: play.title,
        artist: play.artist,
        album: play.album,
        elapsed_ms: play.elapsed_ms,
        is_skip: play.is_skip,
      })),
  };
}

function tally(map, key, base, elapsed) {
  const entry = map.get(key) || { ...base, plays: 0, ms: 0 };
  entry.plays++;
  entry.ms += elapsed;
  map.set(key, entry);
}

function ranked(map) {
  return [...map.values()]
    .sort((a, b) => b.plays - a.plays || b.ms - a.ms)
    .slice(0, 5)
    .map(({ ms, ...rest }) => ({ ...rest, minutes: Math.floor(ms / 60000) }));
}

function emptyDay(date, timezone) {
  return {
    date,
    timezone,
    totals: { minutes_listened: 0, plays: 0, skips: 0, repeats: 0, distinct_tracks: 0, distinct_artists: 0 },
    previous_day: { minutes_listened: 0, plays: 0 },
    first_play: null,
    last_play: null,
    hours: Array.from({ length: 24 }, (_, hour) => ({ hour, plays: 0, minutes: 0 })),
    top_tracks: [],
    top_artists: [],
    plays: [],
  };
}

function mulberry(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** YYYY-MM-DD for an instant in a time zone. */
export function localDate(instant, timezone) {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: timezone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(instant);
}
