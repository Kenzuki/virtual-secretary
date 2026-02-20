import { useAppointment, useRescheduleAppointment } from '@/hooks/queries/useAppointments';
import { Modal } from '@/components/ui/Modal';
import { Spinner } from '@/components/ui/Spinner';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { zodResolver } from '@hookform/resolvers/zod';
import { format } from 'date-fns';

const rescheduleSchema = z.object({
  startTime: z.string().min(1, 'Start time is required'),
  durationMinutes: z
    .number()
    .min(15, 'Duration must be at least 15 minutes')
    .max(480, 'Duration cannot exceed 8 hours'),
  reason: z.string().optional(),
});

type RescheduleFormData = z.infer<typeof rescheduleSchema>;

interface RescheduleModalProps {
  appointmentId: string;
  onClose: () => void;
}

/**
 * Modal to reschedule an appointment
 */
export const RescheduleModal = ({ appointmentId, onClose }: RescheduleModalProps) => {
  const { data: appointment, isLoading } = useAppointment(appointmentId);
  const rescheduleMutation = useRescheduleAppointment();
  const { showToast } = useToast();

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<RescheduleFormData>({
    resolver: zodResolver(rescheduleSchema),
    defaultValues: appointment
      ? {
          startTime: format(new Date(appointment.timeSlot.start), "yyyy-MM-dd'T'HH:mm"),
          durationMinutes: appointment.timeSlot.durationMinutes,
          reason: '',
        }
      : undefined,
  });

  const onSubmit = async (data: RescheduleFormData) => {
    try {
      await rescheduleMutation.mutateAsync({
        appointmentId,
        request: {
          startTime: data.startTime,
          durationMinutes: data.durationMinutes,
          reason: data.reason,
        },
      });
      showToast({ type: 'success', message: 'Appointment rescheduled successfully' });
      onClose();
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to reschedule appointment') });
    }
  };

  return (
    <Modal open={true} onClose={onClose} title="Reschedule Appointment">
      {isLoading && (
        <div className="flex justify-center py-8">
          <Spinner size="lg" />
        </div>
      )}

      {appointment && (
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          {/* Current Appointment Info */}
          <div className="rounded-lg bg-muted/50 p-4">
            <div className="text-sm font-medium text-foreground">Current Appointment</div>
            <div className="mt-1 text-sm text-muted-foreground">
              {format(new Date(appointment.timeSlot.start), 'MMMM dd, yyyy HH:mm')} (
              {appointment.timeSlot.durationMinutes} min)
            </div>
            <div className="mt-1 text-sm text-muted-foreground">
              Service: {appointment.serviceType.name}
            </div>
          </div>

          {/* New Start Time */}
          <div>
            <label htmlFor="startTime" className="text-sm font-medium text-foreground">
              New Date & Time *
            </label>
            <input
              id="startTime"
              type="datetime-local"
              {...register('startTime')}
              className="mt-1 w-full rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground focus:outline-none focus:ring-2 focus:ring-ring"
            />
            {errors.startTime && (
              <p className="mt-1 text-xs text-red-600">{errors.startTime.message}</p>
            )}
          </div>

          {/* Duration */}
          <div>
            <label htmlFor="durationMinutes" className="text-sm font-medium text-foreground">
              Duration (minutes) *
            </label>
            <input
              id="durationMinutes"
              type="number"
              min={15}
              max={480}
              step={15}
              {...register('durationMinutes', { valueAsNumber: true })}
              className="mt-1 w-full rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground focus:outline-none focus:ring-2 focus:ring-ring"
            />
            {errors.durationMinutes && (
              <p className="mt-1 text-xs text-red-600">{errors.durationMinutes.message}</p>
            )}
          </div>

          {/* Reason */}
          <div>
            <label htmlFor="reason" className="text-sm font-medium text-foreground">
              Reason (optional)
            </label>
            <textarea
              id="reason"
              {...register('reason')}
              rows={3}
              className="mt-1 w-full rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground focus:outline-none focus:ring-2 focus:ring-ring"
              placeholder="Enter reason for rescheduling..."
            />
          </div>

          {/* Actions */}
          <div className="flex justify-end gap-2 border-t border-border pt-4">
            <button
              type="button"
              onClick={onClose}
              disabled={rescheduleMutation.isPending}
              className="rounded-md border border-border bg-background px-4 py-2 text-sm font-medium text-foreground hover:bg-accent disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={rescheduleMutation.isPending}
              className="rounded-md bg-green-600 px-4 py-2 text-sm font-medium text-white hover:bg-green-700 disabled:opacity-50"
            >
              {rescheduleMutation.isPending ? 'Rescheduling...' : 'Reschedule'}
            </button>
          </div>
        </form>
      )}
    </Modal>
  );
};
