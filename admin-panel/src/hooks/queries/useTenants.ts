import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { tenantsApi } from '@/api/endpoints/tenants';
import { queryKeys } from '@/api/queryKeys';
import type { UpdateTenantRequest, BusinessHoursRequest, ServiceRequest, FAQRequest } from '@/api/types';

export const useTenant = () => {
  return useQuery({
    queryKey: queryKeys.tenant.all,
    queryFn: tenantsApi.getCurrent,
  });
};

export const useUpdateTenant = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: UpdateTenantRequest) => tenantsApi.update(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.tenant.all });
    },
  });
};

export const useUpdateBusinessHours = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tenantId, data }: { tenantId: string; data: BusinessHoursRequest }) =>
      tenantsApi.updateBusinessHours(tenantId, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.tenant.all });
    },
  });
};

export const useAddService = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tenantId, data }: { tenantId: string; data: ServiceRequest }) =>
      tenantsApi.addService(tenantId, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.tenant.all });
    },
  });
};

export const useRemoveService = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tenantId, serviceId }: { tenantId: string; serviceId: string }) =>
      tenantsApi.removeService(tenantId, serviceId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.tenant.all });
    },
  });
};

export const useAddFAQ = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tenantId, data }: { tenantId: string; data: FAQRequest }) =>
      tenantsApi.addFAQ(tenantId, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.tenant.all });
    },
  });
};

export const useRemoveFAQ = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tenantId, question }: { tenantId: string; question: string }) =>
      tenantsApi.removeFAQ(tenantId, question),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.tenant.all });
    },
  });
};
