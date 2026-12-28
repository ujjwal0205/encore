"use client";

import { fetchMe, logout, type UserResponse } from "@/lib/auth-api";
import {
  refreshAccessToken,
  setAccessToken,
  setSessionExpireHandler,
} from "@/lib/session";
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";

type AuthState =
  | { status: "loading" }
  | { status: "authenticated"; user: UserResponse }
  | { status: "anonymous" };

type AuthContextValue = AuthState & {
  signIn: (accessToken: string) => Promise<void>;
  signOut: () => Promise<void>;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [state, setState] = useState<AuthState>({ status: "loading" });

  useEffect(() => {
    let cancelled = false;
    setSessionExpireHandler(() => setState({ status: "anonymous" }));

    async function restoreSession() {
      try {
        const token = await refreshAccessToken();
        if (cancelled) return;
        if (!token) {
          setState({ status: "anonymous" });
          return;
        }
        const user = await fetchMe();
        if (!cancelled) setState({ status: "authenticated", user });
      } catch {
        if (!cancelled) setState({ status: "anonymous" });
      }
    }
    void restoreSession();

    return () => {
      cancelled = true;
      setSessionExpireHandler(null);
    };
  }, []);

  const signIn = useCallback(async (accessToken: string) => {
    setAccessToken(accessToken);
    const user = await fetchMe();
    setState({ status: "authenticated", user });
  }, []);

  const signOut = useCallback(async () => {
    try {
      await logout();
    } catch {
      // Backend fail ho toh bhi user ne Log out dabaya hai: frontend se logout karo
    }

    setAccessToken(null);

    // Jaan-boojh kar full page load (router.push nahi): memory mein pada saara
    // user data saaf, aur RequireAuth ke "/login" redirect se takraav nahi
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination
    window.location.assign("/");
  }, []);

  const value = useMemo(
    () => ({
      ...state,
      signIn,
      signOut,
    }),
    [state, signIn, signOut],
  );

  return <AuthContext value={value}>{children}</AuthContext>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used inside <AuthProvider>");
  }
  return context;
}
