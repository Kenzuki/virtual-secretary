import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { appointmentsApi } from '@/api/endpoints/appointments';
import type {
  RescheduleAppointmentRequest,
  CancelAppointmentRequest,
} from '@/api/types';

export const useAppointments = (params?: {
  page?: number;
  size?: number;
  status?: string;
  startDate?: string;
  endDate?: string;
  customerPhone?: string;
}) => {
  return useQuery({
    queryKey: ['appointments', params],
    queryFn: () => appointmentsApi.list(params),
  });
};

export const useAppointment = (appointmentId: string | null) => {
  return useQuery({
    queryKey: ['appointments', appointmentId],
    queryFn: () => appointmentsApi.getById(appointmentId!),
    enabled: !!appointmentId,
  });
};

export const useAppointmentStatistics = () => {
  return useQuery({
    queryKey: ['appointments', 'statistics'],
    queryFn: appointmentsApi.getStatistics,
  });
};

export const useRescheduleAppointment = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      appointmentId,
      request,
    }: {
      appointmentId: string;
      request: RescheduleAppointmentRequest;
    }) => appointmentsApi.reschedule(appointmentId, request),
    onSuccess: (data) => {
      // Invalidate list queries
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      // Update single appointment cache
      queryClient.setQueryData(['appointments', data.id], data);
    },
  });
};

export const useCancelAppointment = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({
      appointmentId,
      request,
    }: {
      appointmentId: string;
      request: CancelAppointmentRequest;
    }) => appointmentsApi.cancel(appointmentId, request),
    onSuccess: (data) => {
      // Invalidate list queries
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      // Update single appointment cache
      queryClient.setQueryData(['appointments', data.id], data);
    },
  });
};

export const useConfirmAppointment = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (appointmentId: string) => appointmentsApi.confirm(appointmentId),
    onSuccess: (data) => {
      // Invalidate list queries
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      // Update single appointment cache
      queryClient.setQueryData(['appointments', data.id], data);
    },
  });
};
