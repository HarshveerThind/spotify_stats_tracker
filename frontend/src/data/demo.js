const names = [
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
const artistNames = [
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
const albumNames = [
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
