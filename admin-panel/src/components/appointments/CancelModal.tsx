import { useAppointment, useCancelAppointment } from '@/hooks/queries/useAppointments';
import { Modal } from '@/components/ui/Modal';
import { Spinner } from '@/components/ui/Spinner';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { zodResolver } from '@hookform/resolvers/zod';
import { format } from 'date-fns';

const cancelSchema = z.object({
  reason: z.string().min(3, 'Reason must be at least 3 characters').max(500),
});

type CancelFormData = z.infer<typeof cancelSchema>;

interface CancelModalProps {
  appointmentId: string;
  onClose: () => void;
}

/**
 * Modal to cancel an appointment
 */
export const CancelModal = ({ appointmentId, onClose }: CancelModalProps) => {
  const { data: appointment, isLoading } = useAppointment(appointmentId);
  const cancelMutation = useCancelAppointment();
  const { showToast } = useToast();

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<CancelFormData>({
    resolver: zodResolver(cancelSchema),
  });

  const onSubmit = async (data: CancelFormData) => {
    try {
      await cancelMutation.mutateAsync({
        appointmentId,
        request: { reason: data.reason },
      });
      showToast({ type: 'success', message: 'Appointment cancelled successfully' });
      onClose();
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to cancel appointment') });
    }
  };

  return (
    <Modal open={true} onClose={onClose} title="Cancel Appointment">
      {isLoading && (
        <div className="flex justify-center py-8">
          <Spinner size="lg" />
        </div>
      )}

      {appointment && (
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          {/* Appointment Info */}
          <div className="rounded-lg bg-red-50 p-4">
            <div className="text-sm font-medium text-red-900">
              You are about to cancel this appointment
            </div>
            <div className="mt-2 text-sm text-red-700">
              {format(new Date(appointment.timeSlot.start), 'MMMM dd, yyyy HH:mm')}
            </div>
            <div className="text-sm text-red-700">
              Customer: {appointment.customerName || 'Unknown'}
            </div>
            <div className="text-sm text-red-700">Service: {appointment.serviceType.name}</div>
          </div>

          {/* Cancellation Reason */}
          <div>
            <label htmlFor="reason" className="text-sm font-medium text-foreground">
              Cancellation Reason *
            </label>
            <textarea
              id="reason"
              {...register('reason')}
              rows={4}
              className="mt-1 w-full rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground focus:outline-none focus:ring-2 focus:ring-ring"
              placeholder="Please provide a reason for cancellation..."
            />
            {errors.reason && (
              <p className="mt-1 text-xs text-red-600">{errors.reason.message}</p>
            )}
            <p className="mt-1 text-xs text-muted-foreground">
              Minimum 3 characters required
            </p>
          </div>

          {/* Actions */}
          <div className="flex justify-end gap-2 border-t border-border pt-4">
            <button
              type="button"
              onClick={onClose}
              disabled={cancelMutation.isPending}
              className="rounded-md border border-border bg-background px-4 py-2 text-sm font-medium text-foreground hover:bg-accent disabled:opacity-50"
            >
              Keep Appointment
            </button>
            <button
              type="submit"
              disabled={cancelMutation.isPending}
              className="rounded-md bg-red-600 px-4 py-2 text-sm font-medium text-white hover:bg-red-700 disabled:opacity-50"
            >
              {cancelMutation.isPending ? 'Cancelling...' : 'Cancel Appointment'}
            </button>
          </div>
        </form>
      )}
    </Modal>
  );
};
