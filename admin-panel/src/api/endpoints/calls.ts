import { apiClient } from '../client';
import type { CallResponse, PagedCallResponse } from '../types';

export const callsApi = {
  /**
   * List all calls with pagination
   */
  list: async (params?: {
    page?: number;
    size?: number;
    startDate?: string;
    endDate?: string;
    phoneNumber?: string;
  }): Promise<PagedCallResponse> => {
    const response = await apiClient.get<PagedCallResponse>('/calls', { params });
    return response.data;
  },

  /**
   * Get a specific call by ID
   */
  getById: async (callId: string): Promise<CallResponse> => {
    const response = await apiClient.get<CallResponse>(`/calls/${callId}`);
    return response.data;
  },

  /**
   * Get call statistics
   */
  getStatistics: async (): Promise<{
    totalCalls: number;
    averageDuration: number;
    successRate: number;
  }> => {
    const response = await apiClient.get('/calls/statistics');
    return response.data;
  },
};
