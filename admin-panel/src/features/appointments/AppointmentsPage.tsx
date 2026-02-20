import { useState } from 'react';
import { useAppointments, useAppointmentStatistics } from '@/hooks/queries/useAppointments';
import { format } from 'date-fns';
import type { AppointmentStatus } from '@/api/types';
import { AppointmentStatusBadge } from '@/components/appointments/AppointmentStatusBadge';
import { AppointmentStatistics } from '@/components/appointments/AppointmentStatistics';
import { AppointmentDetailModal } from '@/components/appointments/AppointmentDetailModal';
import { RescheduleModal } from '@/components/appointments/RescheduleModal';
import { CancelModal } from '@/components/appointments/CancelModal';
import { Spinner } from '@/components/ui/Spinner';

type ModalType = 'detail' | 'reschedule' | 'cancel' | null;

/**
 * Appointments Page
 * Display paginated list of appointments with filtering and actions
 */
export const AppointmentsPage = () => {
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<AppointmentStatus | ''>('');
  const [selectedAppointmentId, setSelectedAppointmentId] = useState<string | null>(null);
  const [modalType, setModalType] = useState<ModalType>(null);

  const { data, isLoading, isFetching } = useAppointments({
    page,
    size: 20,
    status: statusFilter || undefined,
  });
  const { data: statistics } = useAppointmentStatistics();

  const openModal = (appointmentId: string, type: ModalType) => {
    setSelectedAppointmentId(appointmentId);
    setModalType(type);
  };

  const closeModal = () => {
    setSelectedAppointmentId(null);
    setModalType(null);
  };

  const canModifyAppointment = (status: string) => {
    return ['SCHEDULED', 'CONFIRMED', 'RESCHEDULED'].includes(status);
  };

  if (isLoading) {
    return (
      <div className="flex h-64 items-center justify-center">
        <div className="text-muted-foreground">Loading...</div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground">Appointments</h1>
        <p className="mt-2 text-muted-foreground">View and manage customer appointments</p>
      </div>

      {/* Statistics */}
      {statistics && <AppointmentStatistics statistics={statistics} />}

      {/* Filters */}
      <div className="rounded-lg border border-border bg-card p-4">
        <div className="flex items-center gap-4">
          <label className="text-sm font-medium text-foreground">Filter by status:</label>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as AppointmentStatus | '');
              setPage(0); // Reset to first page
            }}
            className="rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground"
          >
            <option value="">All Statuses</option>
            <option value="SCHEDULED">Scheduled</option>
            <option value="CONFIRMED">Confirmed</option>
            <option value="RESCHEDULED">Rescheduled</option>
            <option value="CANCELLED">Cancelled</option>
            <option value="COMPLETED">Completed</option>
            <option value="NO_SHOW">No Show</option>
          </select>
        </div>
      </div>

      {/* Appointments Table */}
      <div className="relative rounded-lg border border-border bg-card">
        {isFetching && !isLoading && (
          <div className="absolute inset-0 z-10 flex items-center justify-center rounded-lg bg-background/50">
            <Spinner size="md" />
          </div>
        )}
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead className="border-b border-border bg-muted/50">
              <tr>
                <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                  Date & Time
                </th>
                <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                  Customer
                </th>
                <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                  Service
                </th>
                <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                  Status
                </th>
                <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {data?.content.length === 0 && (
                <tr>
                  <td colSpan={5} className="px-6 py-8 text-center text-muted-foreground">
                    No appointments found
                  </td>
                </tr>
              )}
              {data?.content.map((appointment) => (
                <tr key={appointment.id} className="hover:bg-muted/50">
                  <td className="whitespace-nowrap px-6 py-4 text-sm text-foreground">
                    {format(new Date(appointment.timeSlot.start), 'MMM dd, yyyy HH:mm')}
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
                        onClick={() => openModal(appointment.id, 'detail')}
                        className="text-blue-600 hover:text-blue-800"
                      >
                        View
                      </button>
                      {canModifyAppointment(appointment.status) && (
                        <>
                          <button
                            onClick={() => openModal(appointment.id, 'reschedule')}
                            className="text-green-600 hover:text-green-800"
                          >
                            Reschedule
                          </button>
                          <button
                            onClick={() => openModal(appointment.id, 'cancel')}
                            className="text-red-600 hover:text-red-800"
                          >
                            Cancel
                          </button>
                        </>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {/* Pagination */}
        {data && data.totalPages > 1 && (
          <div className="flex items-center justify-between border-t border-border px-6 py-4">
            <div className="text-sm text-muted-foreground">
              Page {page + 1} of {data.totalPages}
            </div>
            <div className="flex gap-2">
              <button
                onClick={() => setPage(Math.max(0, page - 1))}
                disabled={page === 0}
                className="rounded-md border border-border bg-background px-3 py-1 text-sm text-foreground hover:bg-accent disabled:opacity-50"
              >
                Previous
              </button>
              <button
                onClick={() => setPage(Math.min(data.totalPages - 1, page + 1))}
                disabled={page >= data.totalPages - 1}
                className="rounded-md border border-border bg-background px-3 py-1 text-sm text-foreground hover:bg-accent disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Modals */}
      {modalType === 'detail' && selectedAppointmentId && (
        <AppointmentDetailModal appointmentId={selectedAppointmentId} onClose={closeModal} />
      )}
      {modalType === 'reschedule' && selectedAppointmentId && (
        <RescheduleModal appointmentId={selectedAppointmentId} onClose={closeModal} />
      )}
      {modalType === 'cancel' && selectedAppointmentId && (
        <CancelModal appointmentId={selectedAppointmentId} onClose={closeModal} />
      )}
    </div>
  );
};
