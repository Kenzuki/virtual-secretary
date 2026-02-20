import { apiClient } from '@/api/client';

export interface AuthStatus {
  authenticated: boolean;
  tenantId: string | null;
  tenantName: string | null;
}

export const authApi = {
  login: (apiKey: string) =>
    apiClient.post<AuthStatus>('/auth/login', { apiKey }).then((r) => r.data),

  logout: () => apiClient.post('/auth/logout'),

  status: () =>
    apiClient.get<AuthStatus>('/auth/status').then((r) => r.data),
};
