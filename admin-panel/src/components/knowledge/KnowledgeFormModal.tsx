import React, { useEffect } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { knowledgeEntrySchema, type KnowledgeEntryForm } from '@/features/knowledge/schemas';
import { useCreateKnowledge, useUpdateKnowledge } from '@/hooks/queries/useKnowledge';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Modal } from '@/components/ui/Modal';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Label } from '@/components/ui/Label';
import { Textarea } from '@/components/ui/Textarea';
import type { KnowledgeEntryResponse } from '@/api/types';

interface KnowledgeFormModalProps {
  open: boolean;
  onClose: () => void;
  entry?: KnowledgeEntryResponse;
}

export const KnowledgeFormModal: React.FC<KnowledgeFormModalProps> = ({
  open,
  onClose,
  entry,
}) => {
  const { showToast } = useToast();
  const createMutation = useCreateKnowledge();
  const updateMutation = useUpdateKnowledge();

  const isEditMode = !!entry;

  const {
    register,
    handleSubmit,
    formState: { errors },
    reset,
  } = useForm<KnowledgeEntryForm>({
    resolver: zodResolver(knowledgeEntrySchema),
    defaultValues: {
      question: '',
      answer: '',
      category: '',
      metadata: '',
    },
  });

  // Auto-populate form when editing
  useEffect(() => {
    if (entry && open) {
      reset({
        question: entry.question,
        answer: entry.answer,
        category: entry.category,
        metadata: entry.metadata || '',
      });
    } else if (!open) {
      reset({
        question: '',
        answer: '',
        category: '',
        metadata: '',
      });
    }
  }, [entry, open, reset]);

  const onSubmit = async (data: KnowledgeEntryForm) => {
    try {
      // Convert empty metadata to undefined
      const payload = {
        question: data.question,
        answer: data.answer,
        category: data.category,
        metadata: data.metadata?.trim() ? data.metadata : undefined,
      };

      if (isEditMode) {
        await updateMutation.mutateAsync({ entryId: entry.id, data: payload });
        showToast({ type: 'success', message: 'Knowledge entry updated successfully' });
      } else {
        await createMutation.mutateAsync(payload);
        showToast({ type: 'success', message: 'Knowledge entry created successfully' });
      }

      reset();
      onClose();
    } catch (error) {
      showToast({
        type: 'error',
        message: getErrorMessage(error, `Failed to ${isEditMode ? 'update' : 'create'} knowledge entry`),
      });
    }
  };

  const handleClose = () => {
    reset();
    onClose();
  };

  const isPending = createMutation.isPending || updateMutation.isPending;

  return (
    <Modal
      open={open}
      onClose={handleClose}
      title={isEditMode ? 'Edit Knowledge Entry' : 'Add Knowledge Entry'}
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        <div>
          <Label htmlFor="question" required>
            Question
          </Label>
          <Textarea
            id="question"
            {...register('question')}
            error={errors.question?.message}
            rows={2}
            maxLength={1000}
            showCounter
            placeholder="What question does this knowledge entry answer?"
            autoFocus
          />
        </div>

        <div>
          <Label htmlFor="answer" required>
            Answer
          </Label>
          <Textarea
            id="answer"
            {...register('answer')}
            error={errors.answer?.message}
            rows={6}
            maxLength={5000}
            showCounter
            placeholder="Provide a detailed answer..."
          />
        </div>

        <div>
          <Label htmlFor="category" required>
            Category
          </Label>
          <Input
            id="category"
            {...register('category')}
            error={errors.category?.message}
            maxLength={100}
            placeholder="e.g., Products, Services, Policies"
          />
        </div>

        <div>
          <Label htmlFor="metadata">
            Metadata (Optional JSON)
          </Label>
          <Textarea
            id="metadata"
            {...register('metadata')}
            error={errors.metadata?.message}
            rows={3}
            placeholder='{"tags": ["important"], "source": "manual"}'
          />
          {!errors.metadata && (
            <p className="mt-1 text-xs text-muted-foreground">
              Optional: Provide additional metadata as valid JSON
            </p>
          )}
        </div>

        <div className="flex gap-2 pt-4">
          <Button type="submit" loading={isPending}>
            {isEditMode ? 'Update Entry' : 'Add Entry'}
          </Button>
          <Button type="button" variant="ghost" onClick={handleClose} disabled={isPending}>
            Cancel
          </Button>
        </div>
      </form>
    </Modal>
  );
};
