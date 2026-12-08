import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { apiGet, apiPost } from "../lib/api";
import { demoDashboard } from "../data/demo";

const empty = { top: [], summary: null, days: [], recent: [], skips: [] };
export function useDashboard({ range, type, window: historyWindow }) {
  const [user, setUser] = useState(null);
  const [mode, setMode] = useState("demo");
  const [sessionError, setSessionError] = useState("");
  const [data, setData] = useState(empty);
  const [loading, setLoading] = useState(false);
  const [historyErrors, setHistoryErrors] = useState([]);
  const [topError, setTopError] = useState("");
  const [topLoading, setTopLoading] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [syncMessage, setSyncMessage] = useState("");
  const [lastCheckedAt, setLastCheckedAt] = useState(null);
  const [revision, setRevision] = useState(0);
  const [rankingRevision, setRankingRevision] = useState(0);
  const syncInFlight = useRef(null);
  const lastSyncAttempt = useRef(0);
  const loadedWindow = useRef(null);
  const refreshHistory = useCallback(() => setRevision((value) => value + 1), []);
  const reload = useCallback(() => {
    refreshHistory();
    setRankingRevision((value) => value + 1);
  }, [refreshHistory]);
  const demo = useMemo(
    () => demoDashboard({ range, type, window: historyWindow }),
    [range, type, historyWindow],
  );

  const syncRecent = useCallback(() => {
    if (syncInFlight.current) return syncInFlight.current;
    lastSyncAttempt.current = Date.now();
    setSyncing(true);
    setSyncMessage("");
    syncInFlight.current = apiPost("/sync-recent")
      .then((result) => {
        const added = result.counts.new_plays;
        setLastCheckedAt(new Date());
        setSyncMessage(added > 0
          ? `Added ${added} new ${added === 1 ? "play" : "plays"} from Spotify.`
          : "Spotify returned no new plays. Recent listening can take time to appear.");
        refreshHistory();
        return result;
      })
      .catch((error) => {
        setSyncMessage(error.message);
        throw error;
      })
      .finally(() => {
        setSyncing(false);
        syncInFlight.current = null;
      });
    return syncInFlight.current;
  }, [refreshHistory]);

  useEffect(() => {
    const controller = new AbortController();
    apiGet("/api/me", controller.signal)
      .then((profile) => {
        setUser(profile);
        setMode("live");
      })
      .catch((error) => {
        if (error.name !== "AbortError" && error.status !== 401)
          setSessionError(
            "The live service is unavailable. You can still explore the demo.",
          );
      });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (mode !== "live") return;
    const onReturn = () => {
      if (document.visibilityState !== "visible") return;
      refreshHistory();
      if (Date.now() - lastSyncAttempt.current >= 60_000)
        syncRecent().catch(() => {}); // The sync message displays failures.
    };
    onReturn();
    const timer = globalThis.setInterval(() => {
      if (document.visibilityState === "visible") refreshHistory();
    }, 60_000);
    globalThis.addEventListener("focus", onReturn);
    document.addEventListener("visibilitychange", onReturn);
    return () => {
      globalThis.clearInterval(timer);
      globalThis.removeEventListener("focus", onReturn);
      document.removeEventListener("visibilitychange", onReturn);
    };
  }, [mode, refreshHistory, syncRecent]);

  // Rankings come from Spotify. Refreshing stored history must not poll that API.
  useEffect(() => {
    if (mode !== "live") return;
    const controller = new AbortController();
    setTopLoading(true);
    setTopError("");
    apiGet(`/api/top?type=${type}&time_range=${range}&limit=50`, controller.signal)
      .then((result) => {
        if (!controller.signal.aborted)
          setData((previous) => ({ ...previous, top: result.items || [] }));
      })
      .catch((error) => {
        if (error.name !== "AbortError") setTopError(`Spotify rankings: ${error.message}`);
      })
      .finally(() => {
        if (!controller.signal.aborted) setTopLoading(false);
      });
    return () => controller.abort();
  }, [range, type, mode, rankingRevision]);

  useEffect(() => {
    if (mode !== "live") {
      setHistoryErrors([]);
      setLoading(false);
      loadedWindow.current = null;
      return;
    }
    const controller = new AbortController();
    const changedWindow = loadedWindow.current !== historyWindow;
    setLoading(changedWindow);
    if (changedWindow) setData((previous) => ({ ...empty, top: previous.top }));
    loadedWindow.current = historyWindow;
    setHistoryErrors([]);
    const end = new Date();
    const start = new Date(end);
    start.setUTCDate(start.getUTCDate() - Number.parseInt(historyWindow) + 1);
    const endpoints = [
      ["summary", `/api/summary?window=${historyWindow}`, "Listening summary"],
      [
        "days",
        `/api/heatmap?start=${start.toISOString().slice(0, 10)}&end=${end.toISOString().slice(0, 10)}`,
        "Daily activity",
      ],
      ["recent", "/api/recent", "Recent plays"],
      ["skips", `/api/most-skipped?window=${historyWindow}`, "Skip estimates"],
    ];
    Promise.allSettled(
      endpoints.map(([, path]) => apiGet(path, controller.signal)),
    ).then((results) => {
      if (controller.signal.aborted) return;
      const next = {};
      const failures = [];
      results.forEach((result, index) => {
        const [key, , label] = endpoints[index];
        if (result.status === "fulfilled")
          next[key] =
            key === "summary" ? result.value : result.value.items || [];
        else failures.push(`${label}: ${result.reason.message}`);
      });
      setData((previous) => ({ ...previous, ...next }));
      setHistoryErrors([...new Set(failures)]);
      setLoading(false);
    });
    return () => controller.abort();
  }, [historyWindow, mode, revision]);

  return {
    user,
    mode,
    setMode,
    data: mode === "demo" ? demo : data,
    loading,
    errors: mode === "live" ? [...historyErrors, ...(topError ? [topError] : [])] : [],
    topLoading: mode === "live" && topLoading,
    syncing,
    syncRecent,
    syncMessage,
    lastCheckedAt,
    reload,
    revision,
    sessionError,
  };
}

export function useWidgets() {
  const defaults = { activity: true, recent: true };
  const [widgets, setWidgets] = useState(() => {
    try {
      const saved = JSON.parse(localStorage.getItem("track-stack-widgets"));
      return Object.fromEntries(
        Object.entries(defaults).map(([key, fallback]) => [
          key,
          typeof saved?.[key] === "boolean" ? saved[key] : fallback,
        ]),
      );
    } catch {
      return defaults;
    }
  });
  function toggle(key) {
    setWidgets((previous) => {
      const next = { ...previous, [key]: !previous[key] };
      try {
        localStorage.setItem("track-stack-widgets", JSON.stringify(next));
      } catch {
        /* Storage is optional. */
      }
      return next;
    });
  }
  return [widgets, toggle];
}

/** "daily" while the URL hash is #daily, otherwise "overview". */
export function useView() {
  const read = () => (location.hash === "#daily" ? "daily" : "overview");
  const [view, setView] = useState(read);
  useEffect(() => {
    const onChange = () => {
      const next = read();
      setView(next);
      // Overview anchors such as #top only exist once the overview has rendered.
      requestAnimationFrame(() => {
        if (next === "overview" && location.hash)
          document.getElementById(location.hash.slice(1))?.scrollIntoView();
        else globalThis.scrollTo(0, 0);
      });
    };
    globalThis.addEventListener("hashchange", onChange);
    return () => globalThis.removeEventListener("hashchange", onChange);
  }, []);
  return view;
}
