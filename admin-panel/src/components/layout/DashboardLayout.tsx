import { Outlet, Link, useLocation } from 'react-router-dom';
import { useAuthStore } from '@/store/authStore';
import { useTenant } from '@/hooks/queries/useTenants';

/**
 * Main layout for the admin panel
 * - Sidebar navigation
 * - Logout button
 * - Tenant info display
 */
export const DashboardLayout = () => {
  const location = useLocation();
  const logout = useAuthStore((state) => state.logout);
  const { data: tenant } = useTenant();

  const navigation = [
    { name: 'Dashboard', href: '/dashboard', icon: '📊' },
    { name: 'Tenant Settings', href: '/tenants', icon: '⚙️' },
    { name: 'Call History', href: '/calls', icon: '📞' },
    { name: 'Appointments', href: '/appointments', icon: '📅' },
    { name: 'Knowledge Base', href: '/knowledge', icon: '📚' },
  ];

  const isActive = (path: string) => location.pathname === path;

  return (
    <div className="flex h-screen bg-background">
      {/* Sidebar */}
      <aside className="w-64 border-r border-border bg-card">
        <div className="flex h-full flex-col">
          {/* Logo */}
          <div className="border-b border-border p-6">
            <h1 className="text-xl font-bold text-primary">Virtual Secretary</h1>
            {tenant && (
              <p className="mt-1 text-sm text-muted-foreground">{tenant.companyName}</p>
            )}
          </div>

          {/* Navigation */}
          <nav className="flex-1 space-y-1 p-4">
            {navigation.map((item) => (
              <Link
                key={item.href}
                to={item.href}
                className={`flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
                  isActive(item.href)
                    ? 'bg-primary text-primary-foreground'
                    : 'text-muted-foreground hover:bg-accent hover:text-accent-foreground'
                }`}
              >
                <span className="text-lg">{item.icon}</span>
                {item.name}
              </Link>
            ))}
          </nav>

          {/* Logout */}
          <div className="border-t border-border p-4">
            <button
              onClick={() => {
                logout();
                window.location.href = '/login';
              }}
              className="w-full rounded-lg bg-destructive px-3 py-2 text-sm font-medium text-destructive-foreground transition-colors hover:bg-destructive/90"
            >
              Logout
            </button>
          </div>
        </div>
      </aside>

      {/* Main content */}
      <main className="flex-1 overflow-y-auto">
        <div className="container mx-auto p-8">
          <Outlet />
        </div>
      </main>
    </div>
  );
};
