import { apiClient } from '../client';
import type { TenantConfiguration, UpdateTenantRequest, BusinessHoursRequest, ServiceRequest, FAQRequest } from '../types';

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

  /**
   * Update business hours for a specific day
   */
  updateBusinessHours: async (tenantId: string, data: BusinessHoursRequest): Promise<void> => {
    const response = await apiClient.patch(`/tenants/${tenantId}/business-hours`, data);
    return response.data;
  },

  /**
   * Add a new service
   */
  addService: async (tenantId: string, data: ServiceRequest): Promise<void> => {
    const response = await apiClient.post(`/tenants/${tenantId}/services`, data);
    return response.data;
  },

  /**
   * Remove a service
   */
  removeService: async (tenantId: string, serviceId: string): Promise<void> => {
    const response = await apiClient.delete(`/tenants/${tenantId}/services/${serviceId}`);
    return response.data;
  },

  /**
   * Add a new FAQ
   */
  addFAQ: async (tenantId: string, data: FAQRequest): Promise<void> => {
    const response = await apiClient.post(`/tenants/${tenantId}/faq`, data);
    return response.data;
  },

  /**
   * Remove an FAQ
   */
  removeFAQ: async (tenantId: string, question: string): Promise<void> => {
    const response = await apiClient.delete(`/tenants/${tenantId}/faq`, {
      params: { question }
    });
    return response.data;
  },
};
