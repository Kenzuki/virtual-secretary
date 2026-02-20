import React, { useState, useEffect } from 'react';
import type { TenantConfiguration, DayOfWeek, BusinessHours } from '@/api/types';
import { useUpdateBusinessHours } from '@/hooks/queries/useTenants';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Button } from '@/components/ui/Button';
import { DayTimeEditor } from './DayTimeEditor';
import { businessHoursSchema } from '@/features/tenants/schemas';

interface BusinessHoursEditorProps {
  tenant: TenantConfiguration;
}

const DAYS_OF_WEEK: DayOfWeek[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];

export const BusinessHoursEditor: React.FC<BusinessHoursEditorProps> = ({ tenant }) => {
  const [localHours, setLocalHours] = useState<BusinessHours[]>(tenant.businessHours);
  const [errors, setErrors] = useState<Partial<Record<DayOfWeek, string | undefined>>>({});
  const { showToast } = useToast();
  const updateMutation = useUpdateBusinessHours();

  useEffect(() => {
    setLocalHours(tenant.businessHours);
  }, [tenant.businessHours]);

  const handleDayChange = (day: DayOfWeek, updated: BusinessHours) => {
    setLocalHours((prev) => prev.map((h) => (h.dayOfWeek === day ? updated : h)));
    // Clear error for this day when user makes changes
    setErrors((prev) => ({ ...prev, [day]: undefined }));
  };

  const validateAll = (): boolean => {
    const newErrors: Partial<Record<DayOfWeek, string | undefined>> = {};
    let isValid = true;

    localHours.forEach((hours) => {
      const result = businessHoursSchema.safeParse(hours);
      if (!result.success) {
        newErrors[hours.dayOfWeek] = result.error.errors[0]?.message;
        isValid = false;
      }
    });

    setErrors(newErrors);
    return isValid;
  };

  const handleSaveAll = async () => {
    if (!validateAll()) {
      showToast({ type: 'error', message: 'Please fix validation errors' });
      return;
    }

    try {
      // Find modified days by comparing with original
      const modifiedDays = localHours.filter((local) => {
        const original = tenant.businessHours.find((h) => h.dayOfWeek === local.dayOfWeek);
        if (!original) return true;
        return (
          original.closed !== local.closed ||
          original.openTime !== local.openTime ||
          original.closeTime !== local.closeTime
        );
      });

      if (modifiedDays.length === 0) {
        showToast({ type: 'info', message: 'No changes to save' });
        return;
      }

      // Update all modified days
      await Promise.all(
        modifiedDays.map((hours) =>
          updateMutation.mutateAsync({
            tenantId: tenant.id,
            data: {
              dayOfWeek: hours.dayOfWeek,
              openTime: hours.openTime,
              closeTime: hours.closeTime,
              closed: hours.closed,
            },
          })
        )
      );

      showToast({ type: 'success', message: 'Business hours updated successfully' });
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to update business hours') });
    }
  };

  const hasChanges = () => {
    return localHours.some((local) => {
      const original = tenant.businessHours.find((h) => h.dayOfWeek === local.dayOfWeek);
      if (!original) return true;
      return (
        original.closed !== local.closed ||
        original.openTime !== local.openTime ||
        original.closeTime !== local.closeTime
      );
    });
  };

  return (
    <div className="rounded-lg border border-border bg-card p-6">
      <div className="mb-4">
        <h3 className="text-lg font-semibold">Business Hours</h3>
        <p className="text-sm text-muted-foreground mt-1">
          Set your operating hours for each day of the week
        </p>
      </div>

      <div className="space-y-2">
        {DAYS_OF_WEEK.map((day) => {
          const hours = localHours.find((h) => h.dayOfWeek === day) || {
            dayOfWeek: day,
            openTime: null,
            closeTime: null,
            closed: true,
          };
          return (
            <DayTimeEditor
              key={day}
              day={day}
              hours={hours}
              onChange={(updated) => handleDayChange(day, updated)}
              error={errors[day]}
            />
          );
        })}
      </div>

      <div className="mt-4 flex gap-2">
        <Button
          onClick={handleSaveAll}
          loading={updateMutation.isPending}
          disabled={!hasChanges()}
        >
          Save Business Hours
        </Button>
        {hasChanges() && (
          <Button
            variant="ghost"
            onClick={() => setLocalHours(tenant.businessHours)}
            disabled={updateMutation.isPending}
          >
            Reset
          </Button>
        )}
      </div>
    </div>
  );
};
