import axios, { type AxiosError } from 'axios';
import { useAuthStore } from '@/store/authStore';

/**
 * Axios instance configured for Virtual Secretary API.
 * - Base URL: /api (proxied to localhost:8080 in dev)
 * - withCredentials: true — sends httpOnly session cookie automatically
 * - 401 handling: clears in-memory auth state and redirects to login
 */
export const apiClient = axios.create({
  baseURL: '/api',
  headers: {
    'Content-Type': 'application/json',
  },
  withCredentials: true,
});

// Response interceptor: Handle 401 errors
apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError) => {
    const isAuthEndpoint = error.config?.url?.startsWith('/auth/');
    if (error.response?.status === 401 && !isAuthEndpoint) {
      useAuthStore.getState().logout();
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);
