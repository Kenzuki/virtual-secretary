import { useAppointment, useConfirmAppointment } from '@/hooks/queries/useAppointments';
import { Modal } from '@/components/ui/Modal';
import { Spinner } from '@/components/ui/Spinner';
import { AppointmentStatusBadge } from './AppointmentStatusBadge';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';

interface AppointmentDetailModalProps {
  appointmentId: string;
  onClose: () => void;
}

/**
 * Modal to display appointment details
 */
export const AppointmentDetailModal = ({
  appointmentId,
  onClose,
}: AppointmentDetailModalProps) => {
  const { data: appointment, isLoading } = useAppointment(appointmentId);
  const confirmMutation = useConfirmAppointment();
  const { showToast } = useToast();

  const handleConfirm = async () => {
    try {
      await confirmMutation.mutateAsync(appointmentId);
      showToast({ type: 'success', message: 'Appointment confirmed successfully' });
      onClose();
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to confirm appointment') });
    }
  };

  const canConfirm = appointment?.status === 'SCHEDULED';

  return (
    <Modal open={true} onClose={onClose} title="Appointment Details">
      {isLoading && (
        <div className="flex justify-center py-8">
          <Spinner size="lg" />
        </div>
      )}

      {appointment && (
        <div className="space-y-4">
          {/* Status */}
          <div>
            <label className="text-sm font-medium text-muted-foreground">Status</label>
            <div className="mt-1">
              <AppointmentStatusBadge status={appointment.status} />
            </div>
          </div>

          {/* Date & Time */}
          <div>
            <label className="text-sm font-medium text-muted-foreground">Date & Time</label>
            <div className="mt-1 text-foreground">
              {new Date(appointment.timeSlot.start).toLocaleDateString('en-US', { month: 'long', day: '2-digit', year: 'numeric' })} at{' '}
              {new Date(appointment.timeSlot.start).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', hour12: false })}
            </div>
            <div className="text-sm text-muted-foreground">
              Duration: {appointment.timeSlot.durationMinutes} minutes
            </div>
          </div>

          {/* Service */}
          <div>
            <label className="text-sm font-medium text-muted-foreground">Service</label>
            <div className="mt-1 text-foreground">{appointment.serviceType.name}</div>
          </div>

          {/* Customer */}
          <div>
            <label className="text-sm font-medium text-muted-foreground">Customer</label>
            <div className="mt-1 text-foreground">
              {appointment.customerName || 'Unknown'}
            </div>
            {appointment.customerPhone && (
              <div className="text-sm text-muted-foreground">{appointment.customerPhone}</div>
            )}
            {appointment.customerEmail && (
              <div className="text-sm text-muted-foreground">{appointment.customerEmail}</div>
            )}
          </div>

          {/* Notes */}
          {appointment.notes && (
            <div>
              <label className="text-sm font-medium text-muted-foreground">Notes</label>
              <div className="mt-1 text-foreground">{appointment.notes}</div>
            </div>
          )}

          {/* Cancellation Reason */}
          {appointment.cancellationReason && (
            <div>
              <label className="text-sm font-medium text-muted-foreground">
                Cancellation Reason
              </label>
              <div className="mt-1 text-foreground">{appointment.cancellationReason}</div>
            </div>
          )}

          {/* Actions */}
          <div className="flex justify-end gap-2 border-t border-border pt-4">
            {canConfirm && (
              <button
                onClick={handleConfirm}
                disabled={confirmMutation.isPending}
                className="rounded-md bg-green-600 px-4 py-2 text-sm font-medium text-white hover:bg-green-700 disabled:opacity-50"
              >
                {confirmMutation.isPending ? 'Confirming...' : 'Confirm'}
              </button>
            )}
            <button
              onClick={onClose}
              className="rounded-md border border-border bg-background px-4 py-2 text-sm font-medium text-foreground hover:bg-accent"
            >
              Close
            </button>
          </div>
        </div>
      )}
    </Modal>
  );
};
