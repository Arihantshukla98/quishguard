import { create } from 'zustand';
import { persist } from 'zustand/middleware';

/**
 * Auth store — Zustand with selective persistence.
 * accessToken: memory ONLY (Zustand state) — NEVER in localStorage
 * refreshToken: localStorage only
 * user: localStorage (non-sensitive)
 */
export const useAuthStore = create(
  persist(
    (set) => ({
      // accessToken stored in memory only (not persisted)
      accessToken: null,
      refreshToken: null,
      user: null,
      isAuthenticated: false,

      setAuth: ({ accessToken, refreshToken, userId, email, role }) =>
        set({
          accessToken,
          refreshToken: refreshToken ?? null,
          user: userId ? { id: userId, email, role } : null,
          isAuthenticated: true,
        }),

      clearAuth: () =>
        set({
          accessToken: null,
          refreshToken: null,
          user: null,
          isAuthenticated: false,
        }),
    }),
    {
      name: 'qg-auth',
      // Only persist refreshToken and user — NOT accessToken
      partialize: (state) => ({
        refreshToken: state.refreshToken,
        user: state.user,
        isAuthenticated: state.isAuthenticated,
      }),
    }
  )
);
