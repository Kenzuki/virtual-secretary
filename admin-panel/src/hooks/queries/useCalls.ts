import { useQuery } from '@tanstack/react-query';
import { callsApi } from '@/api/endpoints/calls';
import { queryKeys } from '@/api/queryKeys';
import type { CallStatus } from '@/api/types';

export const useCalls = (params?: {
  page?: number;
  size?: number;
  status?: CallStatus | '';
  startDate?: string;
  endDate?: string;
  phoneNumber?: string;
}) => {
  return useQuery({
    queryKey: queryKeys.calls.list(params),
    queryFn: () => callsApi.list(params),
  });
};

export const useCall = (callId: string) => {
  return useQuery({
    queryKey: queryKeys.calls.detail(callId),
    queryFn: () => callsApi.getById(callId),
    enabled: !!callId,
  });
};

export const useCallStatistics = () => {
  return useQuery({
    queryKey: queryKeys.calls.statistics(),
    queryFn: callsApi.getStatistics,
  });
};
