import { useTenant } from '@/hooks/queries/useTenants';

/**
 * Tenant Settings Page
 * Placeholder for tenant configuration management
 */
export const TenantsPage = () => {
  const { data: tenant, isLoading } = useTenant();

  if (isLoading) {
    return (
      <div className="flex h-64 items-center justify-center">
        <div className="text-muted-foreground">Loading...</div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold text-foreground">Tenant Settings</h1>
        <p className="mt-2 text-muted-foreground">Manage your business configuration</p>
      </div>

      {tenant && (
        <div className="space-y-6">
          {/* Basic Info */}
          <div className="rounded-lg border border-border bg-card p-6">
            <h2 className="text-xl font-semibold text-foreground">Basic Information</h2>
            <div className="mt-4 space-y-4">
              <div>
                <label className="text-sm font-medium text-muted-foreground">Company Name</label>
                <div className="mt-1 text-foreground">{tenant.companyName}</div>
              </div>
              <div>
                <label className="text-sm font-medium text-muted-foreground">Industry</label>
                <div className="mt-1 text-foreground">{tenant.industry || 'Not specified'}</div>
              </div>
            </div>
          </div>

          {/* Business Hours */}
          <div className="rounded-lg border border-border bg-card p-6">
            <h2 className="text-xl font-semibold text-foreground">Business Hours</h2>
            <div className="mt-4 space-y-2">
              {tenant.businessHours.map((hours) => (
                <div key={hours.dayOfWeek} className="flex justify-between text-sm">
                  <span className="text-muted-foreground">{hours.dayOfWeek}</span>
                  <span className="text-foreground">
                    {hours.closed ? 'Closed' : `${hours.openTime} - ${hours.closeTime}`}
                  </span>
                </div>
              ))}
            </div>
          </div>

          {/* Services */}
          <div className="rounded-lg border border-border bg-card p-6">
            <h2 className="text-xl font-semibold text-foreground">Services</h2>
            <div className="mt-4 space-y-4">
              {tenant.services.map((service, index) => (
                <div key={index} className="border-b border-border pb-4 last:border-0">
                  <h3 className="font-medium text-foreground">{service.name}</h3>
                  <p className="mt-1 text-sm text-muted-foreground">{service.description}</p>
                  <div className="mt-2 flex gap-4 text-sm">
                    <span className="text-muted-foreground">
                      Duration: {service.durationMinutes} min
                    </span>
                    <span className="text-muted-foreground">
                      Price: {service.price} {service.currency}
                    </span>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* FAQs */}
          <div className="rounded-lg border border-border bg-card p-6">
            <h2 className="text-xl font-semibold text-foreground">FAQs</h2>
            <div className="mt-4 space-y-4">
              {tenant.faqs.map((faq, index) => (
                <div key={index} className="border-b border-border pb-4 last:border-0">
                  <h3 className="font-medium text-foreground">{faq.question}</h3>
                  <p className="mt-1 text-sm text-muted-foreground">{faq.answer}</p>
                  {faq.category && (
                    <span className="mt-2 inline-block rounded bg-secondary px-2 py-1 text-xs text-secondary-foreground">
                      {faq.category}
                    </span>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
