import React, { useState } from 'react';
import type { TenantConfiguration } from '@/api/types';
import { useRemoveService } from '@/hooks/queries/useTenants';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Button } from '@/components/ui/Button';
import { Table, TableRow, TableCell } from '@/components/ui/Table';
import { ServiceFormModal } from './ServiceFormModal';

interface ServicesSectionProps {
  tenant: TenantConfiguration;
}

export const ServicesSection: React.FC<ServicesSectionProps> = ({ tenant }) => {
  const [isModalOpen, setIsModalOpen] = useState(false);
  const { showToast } = useToast();
  const removeMutation = useRemoveService();

  const handleDelete = async (serviceId: string, serviceName: string) => {
    if (window.confirm(`Are you sure you want to delete "${serviceName}"?`)) {
      try {
        await removeMutation.mutateAsync({ tenantId: tenant.id, serviceId });
        showToast({ type: 'success', message: 'Service deleted successfully' });
      } catch (error) {
        showToast({ type: 'error', message: getErrorMessage(error, 'Failed to delete service') });
      }
    }
  };

  const formatPrice = (price: number, currency: string) => {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency: currency,
    }).format(price);
  };

  return (
    <>
      <div className="rounded-lg border border-border bg-card p-6">
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h3 className="text-lg font-semibold">Services</h3>
            <p className="text-sm text-muted-foreground mt-1">
              Manage services that customers can book
            </p>
          </div>
          <Button size="sm" onClick={() => setIsModalOpen(true)}>
            Add Service
          </Button>
        </div>

        {tenant.services.length === 0 ? (
          <div className="text-center py-8 text-muted-foreground">
            <p>No services added yet. Click "Add Service" to get started.</p>
          </div>
        ) : (
          <Table headers={['Name', 'Description', 'Duration', 'Price', 'Status', 'Actions']}>
            {tenant.services.map((service) => (
              <TableRow key={service.id}>
                <TableCell>
                  <span className="font-medium">{service.name}</span>
                </TableCell>
                <TableCell>
                  <span className="text-sm text-muted-foreground">
                    {service.description
                      ? service.description.length > 100
                        ? service.description.substring(0, 100) + '...'
                        : service.description
                      : '—'}
                  </span>
                </TableCell>
                <TableCell>
                  <span className="text-sm">{service.durationMinutes} min</span>
                </TableCell>
                <TableCell>
                  <span className="text-sm">{formatPrice(service.price, service.currency)}</span>
                </TableCell>
                <TableCell>
                  <span
                    className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                      service.active
                        ? 'bg-green-100 text-green-700'
                        : 'bg-gray-100 text-gray-700'
                    }`}
                  >
                    {service.active ? 'Active' : 'Inactive'}
                  </span>
                </TableCell>
                <TableCell>
                  <Button
                    variant="destructive"
                    size="sm"
                    onClick={() => handleDelete(service.id, service.name)}
                    loading={removeMutation.isPending}
                  >
                    Delete
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </Table>
        )}
      </div>

      <ServiceFormModal open={isModalOpen} onClose={() => setIsModalOpen(false)} tenantId={tenant.id} />
    </>
  );
};
