import { memo } from 'react';
import { formatDateTime } from '@/lib/utils';
import { AppointmentStatusBadge } from '@/components/appointments/AppointmentStatusBadge';
import type { AppointmentResponse } from '@/api/types';

interface AppointmentRowProps {
  appointment: AppointmentResponse;
  onView: (id: string) => void;
  onReschedule: (id: string) => void;
  onCancel: (id: string) => void;
}

const canModifyAppointment = (status: string) =>
  ['SCHEDULED', 'CONFIRMED', 'RESCHEDULED'].includes(status);

export const AppointmentRow = memo(({ appointment, onView, onReschedule, onCancel }: AppointmentRowProps) => (
  <tr className="hover:bg-muted/50">
    <td className="whitespace-nowrap px-6 py-4 text-sm text-foreground">
      {formatDateTime(appointment.timeSlot.start)}
      <div className="text-xs text-muted-foreground">
        {appointment.timeSlot.durationMinutes} min
      </div>
    </td>
    <td className="px-6 py-4 text-sm text-foreground">
      <div>{appointment.customerName || 'Unknown'}</div>
      {appointment.customerPhone && (
        <div className="text-xs text-muted-foreground">
          {appointment.customerPhone}
        </div>
      )}
    </td>
    <td className="px-6 py-4 text-sm text-foreground">
      {appointment.serviceType.name}
    </td>
    <td className="whitespace-nowrap px-6 py-4 text-sm">
      <AppointmentStatusBadge status={appointment.status} />
    </td>
    <td className="whitespace-nowrap px-6 py-4 text-sm">
      <div className="flex gap-2">
        <button
          onClick={() => onView(appointment.id)}
          className="text-blue-600 hover:text-blue-800"
        >
          View
        </button>
        {canModifyAppointment(appointment.status) && (
          <>
            <button
              onClick={() => onReschedule(appointment.id)}
              className="text-green-600 hover:text-green-800"
            >
              Reschedule
            </button>
            <button
              onClick={() => onCancel(appointment.id)}
              className="text-red-600 hover:text-red-800"
            >
              Cancel
            </button>
          </>
        )}
      </div>
    </td>
  </tr>
));

AppointmentRow.displayName = 'AppointmentRow';
