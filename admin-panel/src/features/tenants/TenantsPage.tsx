import { useTenant } from '@/hooks/queries/useTenants';
import { Spinner } from '@/components/ui/Spinner';
import { CompanyDetailsSection } from '@/components/tenant/CompanyDetailsSection';
import { VoiceConfigSection } from '@/components/tenant/VoiceConfigSection';
import { BusinessHoursEditor } from '@/components/tenant/BusinessHoursEditor';
import { ServicesSection } from '@/components/tenant/ServicesSection';
import { FAQsSection } from '@/components/tenant/FAQsSection';

/**
 * Tenant Settings Page
 * Full CRUD management for tenant configuration
 */
export const TenantsPage = () => {
  const { data: tenant, isLoading, error } = useTenant();

  if (isLoading) {
    return (
      <div className="flex h-64 items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex h-64 items-center justify-center">
        <div className="text-center">
          <p className="text-destructive">Failed to load tenant configuration</p>
          <p className="text-sm text-muted-foreground mt-2">Please try refreshing the page</p>
        </div>
      </div>
    );
  }

  if (!tenant) {
    return (
      <div className="flex h-64 items-center justify-center">
        <p className="text-muted-foreground">No tenant configuration found</p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold text-foreground">Tenant Settings</h1>
        <p className="mt-2 text-muted-foreground">Manage your business configuration</p>
      </div>

      <div className="space-y-6">
        <CompanyDetailsSection tenant={tenant} />
        <VoiceConfigSection tenant={tenant} />
        <BusinessHoursEditor tenant={tenant} />
        <ServicesSection tenant={tenant} />
        <FAQsSection tenant={tenant} />
      </div>
    </div>
  );
};
