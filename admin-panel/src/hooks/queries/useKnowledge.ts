import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { knowledgeApi } from '@/api/endpoints/knowledge';
import type { CreateKnowledgeEntryRequest, UpdateKnowledgeEntryRequest } from '@/api/types';

export const useKnowledge = (params?: {
  page?: number;
  size?: number;
  category?: string;
  search?: string;
}) => {
  return useQuery({
    queryKey: ['knowledge', params],
    queryFn: () => knowledgeApi.list(params),
  });
};

export const useKnowledgeEntry = (entryId: string) => {
  return useQuery({
    queryKey: ['knowledge', entryId],
    queryFn: () => knowledgeApi.getById(entryId),
    enabled: !!entryId,
  });
};

export const useCreateKnowledge = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (data: CreateKnowledgeEntryRequest) => knowledgeApi.create(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['knowledge'] });
    },
  });
};

export const useUpdateKnowledge = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ entryId, data }: { entryId: string; data: UpdateKnowledgeEntryRequest }) =>
      knowledgeApi.update(entryId, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['knowledge'] });
    },
  });
};

export const useDeleteKnowledge = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (entryId: string) => knowledgeApi.delete(entryId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['knowledge'] });
    },
  });
};
