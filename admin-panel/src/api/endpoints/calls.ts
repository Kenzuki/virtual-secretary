import { apiClient } from '../client';
import type { CallResponse, PagedCallResponse, CallStatisticsResponse, CallStatus } from '../types';

export const callsApi = {
  /**
   * List all calls with pagination and filtering
   */
  list: async (params?: {
    page?: number;
    size?: number;
    status?: CallStatus | '';
    startDate?: string;
    endDate?: string;
    phoneNumber?: string;
  }): Promise<PagedCallResponse> => {
    // Filter out empty status
    const filteredParams = params?.status === ''
      ? { ...params, status: undefined }
      : params;

    const response = await apiClient.get<PagedCallResponse>('/calls', { params: filteredParams });
    return response.data;
  },

  /**
   * Get a specific call by ID with transcript
   */
  getById: async (callId: string): Promise<CallResponse> => {
    const response = await apiClient.get<CallResponse>(`/calls/${callId}`);
    return response.data;
  },

  /**
   * Get call statistics for tenant
   */
  getStatistics: async (): Promise<CallStatisticsResponse> => {
    const response = await apiClient.get<CallStatisticsResponse>('/calls/statistics');
    return response.data;
  },
};
