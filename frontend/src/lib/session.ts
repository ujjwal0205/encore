import { ApiError, apiFetch } from "./api";
import type { TokenResponse } from "./auth-api";

let accessToken: string | null = null;

let refreshing: Promise<string | null> | null = null;

let onSessionExpired: (() => void) | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export function setSessionExpireHandler(handler: (() => void) | null) {
  onSessionExpired = handler;
}

export function refreshAccessToken(): Promise<string | null> {
  refreshing ??= withRefreshLock(requestNewToken).finally(() => {
    refreshing = null;
  });
  return refreshing;
}

async function requestNewToken(): Promise<string | null> {
  try {
    const tokens = await apiFetch<TokenResponse>("/api/auth/refresh", {
      method: "POST",
    });
    accessToken = tokens.accessToken;
    return accessToken;
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      accessToken = null;
      return null;
    }
    throw error;
  }
}

async function withRefreshLock(
  task: () => Promise<string | null>,
): Promise<string | null> {
  if (typeof navigator !== "undefined" && navigator.locks) {
    return await navigator.locks.request("encore-refresh", task);
  }

  return task();
}

function withBearer(init: RequestInit, token: string): RequestInit {
  return {
    ...init,
    headers: { ...init.headers, Authorization: `Bearer ${token}` },
  };
}

export async function authFetch<T>(
  path: string,
  init: RequestInit = {},
): Promise<T> {
  const token = accessToken ?? (await refreshAccessToken());

  if (!token) {
    onSessionExpired?.();
    throw new ApiError(401, "Please log in to continue.");
  }

  try {
    return await apiFetch<T>(path, withBearer(init, token));
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) {
      throw error;
    }

    const fresh =
      accessToken && accessToken !== token
        ? accessToken
        : await refreshAccessToken();
    if (!fresh) {
      onSessionExpired?.();
      throw error;
    }

    return apiFetch<T>(path, withBearer(init, fresh));
  }
}
