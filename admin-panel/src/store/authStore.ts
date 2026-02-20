import { create } from 'zustand';

interface AuthState {
  isAuthenticated: boolean;
  tenantId: string | null;
  tenantName: string | null;
  isInitialized: boolean;
  setAuth: (tenantId: string, tenantName: string) => void;
  setInitialized: () => void;
  logout: () => void;
}

/**
 * Zustand store for authentication state.
 * Not persisted — session cookie is the source of truth.
 * On page load, App.tsx calls GET /auth/status to restore state.
 */
export const useAuthStore = create<AuthState>()((set) => ({
  isAuthenticated: false,
  tenantId: null,
  tenantName: null,
  isInitialized: false,
  setAuth: (tenantId, tenantName) => set({ isAuthenticated: true, tenantId, tenantName }),
  setInitialized: () => set({ isInitialized: true }),
  logout: () => set({ isAuthenticated: false, tenantId: null, tenantName: null }),
}));
