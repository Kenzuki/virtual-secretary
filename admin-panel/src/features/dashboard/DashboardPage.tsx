import { useTenant } from '@/hooks/queries/useTenants';
import { useCallStatistics } from '@/hooks/queries/useCalls';

/**
 * Dashboard - Overview of tenant statistics
 */
export const DashboardPage = () => {
  const { data: tenant, isLoading: tenantLoading } = useTenant();
  const { data: stats, isLoading: statsLoading } = useCallStatistics();

  if (tenantLoading || statsLoading) {
    return (
      <div className="flex h-64 items-center justify-center">
        <div className="text-muted-foreground">Loading...</div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold text-foreground">Dashboard</h1>
        <p className="mt-2 text-muted-foreground">Welcome to your Virtual Secretary admin panel</p>
      </div>

      {/* Statistics Cards */}
      <div className="grid gap-6 md:grid-cols-3">
        <div className="rounded-lg border border-border bg-card p-6">
          <div className="text-sm font-medium text-muted-foreground">Total Calls</div>
          <div className="mt-2 text-3xl font-bold text-foreground">
            {stats?.totalCalls || 0}
          </div>
        </div>

        <div className="rounded-lg border border-border bg-card p-6">
          <div className="text-sm font-medium text-muted-foreground">Avg Duration</div>
          <div className="mt-2 text-3xl font-bold text-foreground">
            {stats?.averageDuration ? `${Math.round(stats.averageDuration)}s` : '0s'}
          </div>
        </div>

        <div className="rounded-lg border border-border bg-card p-6">
          <div className="text-sm font-medium text-muted-foreground">Success Rate</div>
          <div className="mt-2 text-3xl font-bold text-foreground">
            {stats?.totalCalls && stats.totalCalls > 0
              ? `${Math.round((stats.completedCalls / stats.totalCalls) * 100)}%`
              : '0%'}
          </div>
        </div>
      </div>

      {/* Tenant Info */}
      {tenant && (
        <div className="rounded-lg border border-border bg-card p-6">
          <h2 className="text-xl font-semibold text-foreground">Tenant Information</h2>
          <dl className="mt-4 grid gap-4 md:grid-cols-2">
            <div>
              <dt className="text-sm font-medium text-muted-foreground">Company Name</dt>
              <dd className="mt-1 text-sm text-foreground">{tenant.companyName}</dd>
            </div>
            <div>
              <dt className="text-sm font-medium text-muted-foreground">Industry</dt>
              <dd className="mt-1 text-sm text-foreground">{tenant.industry || 'Not specified'}</dd>
            </div>
            <div>
              <dt className="text-sm font-medium text-muted-foreground">Contact Email</dt>
              <dd className="mt-1 text-sm text-foreground">{tenant.contactEmail}</dd>
            </div>
            <div>
              <dt className="text-sm font-medium text-muted-foreground">Contact Phone</dt>
              <dd className="mt-1 text-sm text-foreground">{tenant.contactPhone}</dd>
            </div>
          </dl>
        </div>
      )}
    </div>
  );
};
