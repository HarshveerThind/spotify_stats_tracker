export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

async function request(path, options = {}) {
  const response = await fetch(path, {
    credentials: "same-origin",
    ...options,
  });
  if (!response.ok) {
    const messages = {
      401: "Your session has expired. Reconnect Spotify to continue.",
      403: "Spotify access was denied. Check that this account is allowed in your Spotify app, then reconnect.",
      429: "Spotify is receiving too many requests. Please try again in a little while.",
    };
    throw new ApiError(
      messages[response.status] ||
        "Live stats are temporarily unavailable. Please try again.",
      response.status,
    );
  }
  if (response.status === 204) return null;
  return response.json();
}

export const apiGet = (path, signal) => request(path, { signal });
export async function apiPost(path) {
  const csrf = await apiGet("/api/csrf");
  return request(path, {
    method: "POST",
    headers: { [csrf.headerName]: csrf.token },
  });
}

export function spotifyLink(value) {
  try {
    const url = new URL(value);
    return url.protocol === "https:" && url.hostname === "open.spotify.com"
      ? url.href
      : null;
  } catch {
    return null;
  }
}
