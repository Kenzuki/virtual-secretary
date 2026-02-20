import { useEffect, Suspense } from 'react';
import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ProtectedRoute } from './components/ProtectedRoute';
import { DashboardLayout } from './components/layout/DashboardLayout';
import { ErrorBoundary } from './components/ErrorBoundary';
import { ToastProvider, useToast } from './hooks/useToast';
import { ToastContainer } from '@/components/ui';
import { authApi } from '@/api/endpoints/auth';
import { useAuthStore } from '@/store/authStore';

const LoginPage = React.lazy(() =>
  import('./features/auth/LoginPage').then((m) => ({ default: m.LoginPage }))
);
const DashboardPage = React.lazy(() =>
  import('./features/dashboard/DashboardPage').then((m) => ({ default: m.DashboardPage }))
);
const TenantsPage = React.lazy(() =>
  import('./features/tenants/TenantsPage').then((m) => ({ default: m.TenantsPage }))
);
const CallsPage = React.lazy(() =>
  import('./features/calls/CallsPage').then((m) => ({ default: m.CallsPage }))
);
const KnowledgePage = React.lazy(() =>
  import('./features/knowledge/KnowledgePage').then((m) => ({ default: m.KnowledgePage }))
);
const AppointmentsPage = React.lazy(() =>
  import('./features/appointments/AppointmentsPage').then((m) => ({ default: m.AppointmentsPage }))
);

const PageLoader = () => (
  <div className="flex h-screen w-full items-center justify-center">
    <div className="h-8 w-8 animate-spin rounded-full border-4 border-muted border-t-primary" />
  </div>
);

// Create query client
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
      staleTime: 5 * 60 * 1000, // 5 minutes
    },
  },
});

/**
 * Checks session cookie validity on mount by calling GET /api/auth/status.
 * Sets isInitialized when done so ProtectedRoute can render or redirect.
 */
function AuthInitializer({ children }: { children: React.ReactNode }) {
  const { setAuth, setInitialized } = useAuthStore();

  useEffect(() => {
    authApi
      .status()
      .then((status) => {
        if (status.authenticated && status.tenantId && status.tenantName) {
          setAuth(status.tenantId, status.tenantName);
        }
      })
      .catch(() => {
        // Network error or server down — treat as unauthenticated
      })
      .finally(() => {
        setInitialized();
      });
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  return <>{children}</>;
}

function App() {
  return (
    <ErrorBoundary variant="app">
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <BrowserRouter>
          <AuthInitializer>
            <Suspense fallback={<PageLoader />}>
            <Routes>
              {/* Public routes */}
              <Route path="/login" element={<LoginPage />} />

              {/* Protected routes */}
              <Route
                path="/"
                element={
                  <ProtectedRoute>
                    <DashboardLayout />
                  </ProtectedRoute>
                }
              >
                <Route index element={<Navigate to="/dashboard" replace />} />
                <Route path="dashboard" element={<DashboardPage />} />
                <Route path="tenants" element={<TenantsPage />} />
                <Route path="calls" element={<CallsPage />} />
                <Route path="knowledge" element={<KnowledgePage />} />
                <Route path="appointments" element={<AppointmentsPage />} />
              </Route>

              {/* Catch all */}
              <Route path="*" element={<Navigate to="/dashboard" replace />} />
            </Routes>
            </Suspense>
          </AuthInitializer>
        </BrowserRouter>
        <ToastContainerWrapper />
      </ToastProvider>
    </QueryClientProvider>
    </ErrorBoundary>
  );
}

// Wrapper component to use toast context
function ToastContainerWrapper() {
  const { toasts, removeToast } = useToast();
  return <ToastContainer toasts={toasts} onClose={removeToast} />;
}

export default App;
