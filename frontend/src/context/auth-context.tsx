"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from "react";
import { ApiClientError } from "@/lib/api-client";
import {
  fetchCurrentUser,
  loginUser,
  logoutUser,
  refreshSession,
  registerUser,
} from "@/lib/auth-api";
import type { LoginRequest, RegisterRequest, UserProfileDto } from "@/types/auth";

interface AuthContextValue {
  user: UserProfileDto | null;
  loading: boolean;
  login: (payload: LoginRequest) => Promise<UserProfileDto>;
  register: (payload: RegisterRequest) => Promise<UserProfileDto>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfileDto | null>(null);
  const [loading, setLoading] = useState(true);

  const hydrate = useCallback(async () => {
    try {
      const me = await fetchCurrentUser();
      setUser(me);
    } catch (err) {
      if (err instanceof ApiClientError && err.status === 401) {
        try {
          const refreshed = await refreshSession();
          setUser(refreshed);
        } catch {
          setUser(null);
        }
      } else {
        setUser(null);
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void hydrate();
  }, [hydrate]);

  const login = useCallback(async (payload: LoginRequest) => {
    const profile = await loginUser(payload);
    setUser(profile);
    return profile;
  }, []);

  const register = useCallback(async (payload: RegisterRequest) => {
    return registerUser(payload);
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutUser();
    } finally {
      setUser(null);
    }
  }, []);

  const refreshUser = useCallback(async () => {
    setLoading(true);
    await hydrate();
  }, [hydrate]);

  return (
    <AuthContext.Provider
      value={{ user, loading, login, register, logout, refreshUser }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return ctx;
}
