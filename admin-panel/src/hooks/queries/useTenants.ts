import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { tenantsApi } from '@/api/endpoints/tenants';
import type { UpdateTenantRequest } from '@/api/types';

export const useTenant = () => {
  return useQuery({
    queryKey: ['tenant'],
    queryFn: tenantsApi.getCurrent,
  });
};

export const useUpdateTenant = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: UpdateTenantRequest) => tenantsApi.update(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['tenant'] });
    },
  });
};
