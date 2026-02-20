import React, { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { TenantConfiguration } from '@/api/types';
import { companyDetailsSchema, type CompanyDetailsForm } from '@/features/tenants/schemas';
import { useUpdateTenant } from '@/hooks/queries/useTenants';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Label } from '@/components/ui/Label';

interface CompanyDetailsSectionProps {
  tenant: TenantConfiguration;
}

export const CompanyDetailsSection: React.FC<CompanyDetailsSectionProps> = ({ tenant }) => {
  const [isEditing, setIsEditing] = useState(false);
  const { showToast } = useToast();
  const updateMutation = useUpdateTenant();

  const {
    register,
    handleSubmit,
    formState: { errors },
    reset,
  } = useForm<CompanyDetailsForm>({
    resolver: zodResolver(companyDetailsSchema),
    defaultValues: {
      companyName: tenant.companyName,
      industry: tenant.industry || '',
      contactEmail: tenant.contactEmail || '',
      contactPhone: tenant.contactPhone || '',
    },
  });

  const onSubmit = async (data: CompanyDetailsForm) => {
    try {
      await updateMutation.mutateAsync({
        companyName: data.companyName,
        industry: data.industry || undefined,
        contactEmail: data.contactEmail || undefined,
        contactPhone: data.contactPhone || undefined,
      });
      showToast({ type: 'success', message: 'Company details updated successfully' });
      setIsEditing(false);
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to update company details') });
    }
  };

  const handleCancel = () => {
    reset();
    setIsEditing(false);
  };

  if (!isEditing) {
    return (
      <div className="rounded-lg border border-border bg-card p-6">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="text-lg font-semibold">Company Details</h3>
          <Button variant="secondary" size="sm" onClick={() => setIsEditing(true)}>
            Edit
          </Button>
        </div>
        <div className="space-y-3">
          <div>
            <p className="text-sm font-medium text-muted-foreground">Company Name</p>
            <p className="text-base">{tenant.companyName}</p>
          </div>
          {tenant.industry && (
            <div>
              <p className="text-sm font-medium text-muted-foreground">Industry</p>
              <p className="text-base">{tenant.industry}</p>
            </div>
          )}
          {tenant.contactEmail && (
            <div>
              <p className="text-sm font-medium text-muted-foreground">Contact Email</p>
              <p className="text-base">{tenant.contactEmail}</p>
            </div>
          )}
          {tenant.contactPhone && (
            <div>
              <p className="text-sm font-medium text-muted-foreground">Contact Phone</p>
              <p className="text-base">{tenant.contactPhone}</p>
            </div>
          )}
        </div>
      </div>
    );
  }

  return (
    <div className="rounded-lg border border-border bg-card p-6">
      <div className="mb-4">
        <h3 className="text-lg font-semibold">Edit Company Details</h3>
      </div>
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        <div>
          <Label htmlFor="companyName" required>
            Company Name
          </Label>
          <Input
            id="companyName"
            {...register('companyName')}
            error={errors.companyName?.message}
            autoFocus
          />
        </div>

        <div>
          <Label htmlFor="industry">Industry</Label>
          <Input id="industry" {...register('industry')} error={errors.industry?.message} />
        </div>

        <div>
          <Label htmlFor="contactEmail">Contact Email</Label>
          <Input
            id="contactEmail"
            type="email"
            {...register('contactEmail')}
            error={errors.contactEmail?.message}
          />
        </div>

        <div>
          <Label htmlFor="contactPhone">Contact Phone</Label>
          <Input
            id="contactPhone"
            type="tel"
            {...register('contactPhone')}
            error={errors.contactPhone?.message}
            placeholder="+1234567890"
          />
        </div>

        <div className="flex gap-2">
          <Button type="submit" loading={updateMutation.isPending}>
            Save Changes
          </Button>
          <Button
            type="button"
            variant="ghost"
            onClick={handleCancel}
            disabled={updateMutation.isPending}
          >
            Cancel
          </Button>
        </div>
      </form>
    </div>
  );
};
