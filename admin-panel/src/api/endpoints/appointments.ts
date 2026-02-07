import { apiClient } from '../client';
import type {
  AppointmentResponse,
  PagedAppointmentResponse,
  RescheduleAppointmentRequest,
  CancelAppointmentRequest,
  AppointmentStatistics,
} from '../types';

export const appointmentsApi = {
  /**
   * List all appointments with pagination and filters
   */
  list: async (params?: {
    page?: number;
    size?: number;
    status?: string;
    startDate?: string;
    endDate?: string;
    customerPhone?: string;
  }): Promise<PagedAppointmentResponse> => {
    const response = await apiClient.get<PagedAppointmentResponse>('/appointments', {
      params,
    });
    return response.data;
  },

  /**
   * Get a specific appointment by ID
   */
  getById: async (appointmentId: string): Promise<AppointmentResponse> => {
    const response = await apiClient.get<AppointmentResponse>(
      `/appointments/${appointmentId}`
    );
    return response.data;
  },

  /**
   * Reschedule an appointment
   */
  reschedule: async (
    appointmentId: string,
    request: RescheduleAppointmentRequest
  ): Promise<AppointmentResponse> => {
    const response = await apiClient.patch<AppointmentResponse>(
      `/appointments/${appointmentId}/reschedule`,
      request
    );
    return response.data;
  },

  /**
   * Cancel an appointment
   */
  cancel: async (
    appointmentId: string,
    request: CancelAppointmentRequest
  ): Promise<AppointmentResponse> => {
    const response = await apiClient.patch<AppointmentResponse>(
      `/appointments/${appointmentId}/cancel`,
      request
    );
    return response.data;
  },

  /**
   * Confirm an appointment
   */
  confirm: async (appointmentId: string): Promise<AppointmentResponse> => {
    const response = await apiClient.patch<AppointmentResponse>(
      `/appointments/${appointmentId}/confirm`
    );
    return response.data;
  },

  /**
   * Get appointment statistics
   */
  getStatistics: async (): Promise<AppointmentStatistics> => {
    const response = await apiClient.get<AppointmentStatistics>(
      '/appointments/statistics'
    );
    return response.data;
  },
};
