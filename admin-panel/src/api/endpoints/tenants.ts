import { apiClient } from '../client';
import type { TenantConfiguration, UpdateTenantRequest } from '../types';

export const tenantsApi = {
  /**
   * Get current tenant configuration
   */
  getCurrent: async (): Promise<TenantConfiguration> => {
    const response = await apiClient.get<TenantConfiguration>('/tenants/current');
    return response.data;
  },

  /**
   * Update current tenant configuration
   */
  update: async (data: UpdateTenantRequest): Promise<TenantConfiguration> => {
    const response = await apiClient.put<TenantConfiguration>('/tenants/current', data);
    return response.data;
  },
};
