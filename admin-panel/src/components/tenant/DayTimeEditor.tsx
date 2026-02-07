import React from 'react';
import type { BusinessHours, DayOfWeek } from '@/api/types';
import { Label } from '@/components/ui/Label';

interface DayTimeEditorProps {
  day: DayOfWeek;
  hours: BusinessHours;
  onChange: (updated: BusinessHours) => void;
  error?: string;
}

const DAY_LABELS: Record<DayOfWeek, string> = {
  MONDAY: 'Monday',
  TUESDAY: 'Tuesday',
  WEDNESDAY: 'Wednesday',
  THURSDAY: 'Thursday',
  FRIDAY: 'Friday',
  SATURDAY: 'Saturday',
  SUNDAY: 'Sunday',
};

export const DayTimeEditor: React.FC<DayTimeEditorProps> = ({ day, hours, onChange, error }) => {
  const handleOpenTimeChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    onChange({ ...hours, openTime: e.target.value || null });
  };

  const handleCloseTimeChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    onChange({ ...hours, closeTime: e.target.value || null });
  };

  const handleClosedChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    onChange({
      ...hours,
      closed: e.target.checked,
      openTime: e.target.checked ? null : hours.openTime,
      closeTime: e.target.checked ? null : hours.closeTime,
    });
  };

  return (
    <div className="flex items-center gap-4 rounded-md border border-border p-3">
      <div className="w-28">
        <span className="text-sm font-medium">{DAY_LABELS[day]}</span>
      </div>

      <div className="flex items-center gap-2">
        <div className="w-32">
          <input
            type="time"
            value={hours.openTime || ''}
            onChange={handleOpenTimeChange}
            disabled={hours.closed}
            className="flex h-9 w-full rounded-md border border-input bg-background px-3 py-1 text-sm ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50"
          />
        </div>

        <span className="text-sm text-muted-foreground">to</span>

        <div className="w-32">
          <input
            type="time"
            value={hours.closeTime || ''}
            onChange={handleCloseTimeChange}
            disabled={hours.closed}
            className="flex h-9 w-full rounded-md border border-input bg-background px-3 py-1 text-sm ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50"
          />
        </div>
      </div>

      <div className="flex items-center gap-2 ml-auto">
        <input
          type="checkbox"
          id={`closed-${day}`}
          checked={hours.closed}
          onChange={handleClosedChange}
          className="h-4 w-4 rounded border-input"
        />
        <Label htmlFor={`closed-${day}`} className="cursor-pointer">
          Closed
        </Label>
      </div>

      {error && (
        <div className="w-full">
          <p className="text-xs text-destructive">{error}</p>
        </div>
      )}
    </div>
  );
};
