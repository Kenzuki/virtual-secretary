import { apiClient } from '../client';
import type {
  KnowledgeEntryResponse,
  PagedKnowledgeResponse,
  CreateKnowledgeEntryRequest,
  UpdateKnowledgeEntryRequest,
} from '../types';

export const knowledgeApi = {
  /**
   * List all knowledge entries with pagination
   */
  list: async (params?: {
    page?: number;
    size?: number;
    category?: string;
    search?: string;
  }): Promise<PagedKnowledgeResponse> => {
    const response = await apiClient.get<PagedKnowledgeResponse>('/knowledge', { params });
    return response.data;
  },

  /**
   * Get a specific knowledge entry by ID
   */
  getById: async (entryId: string): Promise<KnowledgeEntryResponse> => {
    const response = await apiClient.get<KnowledgeEntryResponse>(`/knowledge/${entryId}`);
    return response.data;
  },

  /**
   * Create a new knowledge entry
   */
  create: async (data: CreateKnowledgeEntryRequest): Promise<KnowledgeEntryResponse> => {
    const response = await apiClient.post<KnowledgeEntryResponse>('/knowledge', data);
    return response.data;
  },

  /**
   * Update a knowledge entry
   */
  update: async (entryId: string, data: UpdateKnowledgeEntryRequest): Promise<KnowledgeEntryResponse> => {
    const response = await apiClient.put<KnowledgeEntryResponse>(`/knowledge/${entryId}`, data);
    return response.data;
  },

  /**
   * Delete a knowledge entry
   */
  delete: async (entryId: string): Promise<void> => {
    await apiClient.delete(`/knowledge/${entryId}`);
  },
};
