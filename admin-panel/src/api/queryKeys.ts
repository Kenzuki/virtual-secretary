import type { CallStatus } from './types';

export const queryKeys = {
  calls: {
    all: ['calls'] as const,
    list: (params?: {
      page?: number;
      size?: number;
      status?: CallStatus | '';
      startDate?: string;
      endDate?: string;
      phoneNumber?: string;
    }) => ['calls', 'list', params] as const,
    detail: (id: string) => ['calls', 'detail', id] as const,
    statistics: () => ['calls', 'statistics'] as const,
  },
  appointments: {
    all: ['appointments'] as const,
    list: (params?: {
      page?: number;
      size?: number;
      status?: string;
      startDate?: string;
      endDate?: string;
      customerPhone?: string;
    }) => ['appointments', 'list', params] as const,
    detail: (id: string) => ['appointments', 'detail', id] as const,
    statistics: () => ['appointments', 'statistics'] as const,
  },
  knowledge: {
    all: ['knowledge'] as const,
    list: (params?: {
      page?: number;
      size?: number;
      category?: string;
      search?: string;
    }) => ['knowledge', 'list', params] as const,
    detail: (id: string) => ['knowledge', 'detail', id] as const,
  },
  tenant: {
    all: ['tenant'] as const,
  },
};
