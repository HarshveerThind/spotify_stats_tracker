import { useCallback, useEffect, useMemo, useState } from "react";
import { apiGet } from "../lib/api";
import { demoDashboard } from "../data/demo";

const empty = { top: [], summary: null, days: [], recent: [], skips: [] };
export function useDashboard({ range, type, window }) {
  const [user, setUser] = useState(null);
  const [mode, setMode] = useState("demo");
  const [sessionError, setSessionError] = useState("");
  const [data, setData] = useState(empty);
  const [loading, setLoading] = useState(false);
  const [errors, setErrors] = useState([]);
  const [revision, setRevision] = useState(0);
  const reload = useCallback(() => setRevision((value) => value + 1), []);
  const demo = useMemo(
    () => demoDashboard({ range, type, window }),
    [range, type, window],
  );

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
    if (mode !== "live") {
      setErrors([]);
      setLoading(false);
      return;
    }
    const controller = new AbortController();
    setLoading(true);
    setData(empty);
    setErrors([]);
    const end = new Date();
    const start = new Date(end);
    start.setUTCDate(start.getUTCDate() - Number.parseInt(window) + 1);
    const endpoints = [
      [
        "top",
        `/api/top?type=${type}&time_range=${range}&limit=50`,
        "Spotify rankings",
      ],
      ["summary", `/api/summary?window=${window}`, "Listening summary"],
      [
        "days",
        `/api/heatmap?start=${start.toISOString().slice(0, 10)}&end=${end.toISOString().slice(0, 10)}`,
        "Daily activity",
      ],
      ["recent", "/api/recent", "Recent plays"],
      ["skips", `/api/most-skipped?window=${window}`, "Skip estimates"],
    ];
    Promise.allSettled(
      endpoints.map(([, path]) => apiGet(path, controller.signal)),
    ).then((results) => {
      if (controller.signal.aborted) return;
      const next = { ...empty };
      const failures = [];
      results.forEach((result, index) => {
        const [key, , label] = endpoints[index];
        if (result.status === "fulfilled")
          next[key] =
            key === "summary" ? result.value : result.value.items || [];
        else failures.push(`${label}: ${result.reason.message}`);
      });
      setData(next);
      setErrors([...new Set(failures)]);
      setLoading(false);
    });
    return () => controller.abort();
  }, [range, type, window, mode, revision]);

  return {
    user,
    mode,
    setMode,
    data: mode === "demo" ? demo : data,
    loading,
    errors,
    reload,
    sessionError,
  };
}

export function useWidgets() {
  const defaults = { activity: true, recent: true, skips: false };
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
