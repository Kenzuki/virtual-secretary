import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface AuthState {
  apiKey: string | null;
  tenantId: string | null;
  setApiKey: (apiKey: string) => void;
  setTenantId: (tenantId: string) => void;
  logout: () => void;
  isAuthenticated: () => boolean;
}

/**
 * Zustand store for authentication state
 * - Persisted to localStorage
 * - Stores API key and tenant ID
 */
export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      apiKey: null,
      tenantId: null,
      setApiKey: (apiKey: string) => set({ apiKey }),
      setTenantId: (tenantId: string) => set({ tenantId }),
      logout: () => {
        set({ apiKey: null, tenantId: null });
        localStorage.removeItem('apiKey');
        localStorage.removeItem('tenantId');
      },
      isAuthenticated: () => !!get().apiKey,
    }),
    {
      name: 'auth-storage',
    }
  )
);
