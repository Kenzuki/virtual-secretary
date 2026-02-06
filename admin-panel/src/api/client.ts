import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios';

/**
 * Axios instance configured for Virtual Secretary API
 * - Base URL: /api (proxied to localhost:8080 in dev)
 * - Automatically adds X-API-Key header from localStorage
 * - Handles 401 errors by clearing auth and redirecting to login
 */
export const apiClient = axios.create({
  baseURL: '/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request interceptor: Add API key to all requests
apiClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const apiKey = localStorage.getItem('apiKey');
    if (apiKey && config.headers) {
      config.headers['X-API-Key'] = apiKey;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor: Handle 401 errors
apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError) => {
    if (error.response?.status === 401) {
      // Clear auth state and redirect to login
      localStorage.removeItem('apiKey');
      localStorage.removeItem('tenantId');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);
