import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { appointmentsApi } from '@/api/endpoints/appointments';
import { queryKeys } from '@/api/queryKeys';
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
    queryKey: queryKeys.appointments.list(params),
    queryFn: () => appointmentsApi.list(params),
  });
};

export const useAppointment = (appointmentId: string | null) => {
  return useQuery({
    queryKey: queryKeys.appointments.detail(appointmentId!),
    queryFn: () => appointmentsApi.getById(appointmentId!),
    enabled: !!appointmentId,
  });
};

export const useAppointmentStatistics = () => {
  return useQuery({
    queryKey: queryKeys.appointments.statistics(),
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
      queryClient.invalidateQueries({ queryKey: queryKeys.appointments.all });
      // Update single appointment cache
      queryClient.setQueryData(queryKeys.appointments.detail(data.id), data);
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
      queryClient.invalidateQueries({ queryKey: queryKeys.appointments.all });
      // Update single appointment cache
      queryClient.setQueryData(queryKeys.appointments.detail(data.id), data);
    },
  });
};

export const useConfirmAppointment = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (appointmentId: string) => appointmentsApi.confirm(appointmentId),
    onSuccess: (data) => {
      // Invalidate list queries
      queryClient.invalidateQueries({ queryKey: queryKeys.appointments.all });
      // Update single appointment cache
      queryClient.setQueryData(queryKeys.appointments.detail(data.id), data);
    },
  });
};
