import React from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { faqSchema, type FAQForm } from '@/features/tenants/schemas';
import { useAddFAQ } from '@/hooks/queries/useTenants';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Modal } from '@/components/ui/Modal';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Label } from '@/components/ui/Label';
import { Textarea } from '@/components/ui/Textarea';

interface FAQFormModalProps {
  open: boolean;
  onClose: () => void;
  tenantId: string;
}

export const FAQFormModal: React.FC<FAQFormModalProps> = ({ open, onClose, tenantId }) => {
  const { showToast } = useToast();
  const addMutation = useAddFAQ();

  const {
    register,
    handleSubmit,
    formState: { errors },
    reset,
    watch,
  } = useForm<FAQForm>({
    resolver: zodResolver(faqSchema),
    defaultValues: {
      question: '',
      answer: '',
      category: '',
    },
  });

  const answer = watch('answer');

  const onSubmit = async (data: FAQForm) => {
    try {
      await addMutation.mutateAsync({
        tenantId,
        data: {
          question: data.question,
          answer: data.answer,
          category: data.category || null,
        },
      });
      showToast({ type: 'success', message: 'FAQ added successfully' });
      reset();
      onClose();
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to add FAQ') });
    }
  };

  const handleClose = () => {
    reset();
    onClose();
  };

  return (
    <Modal open={open} onClose={handleClose} title="Add FAQ">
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
            maxLength={500}
            showCounter
            placeholder="e.g., What are your business hours?"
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
            rows={4}
            maxLength={2000}
            showCounter
            placeholder="Provide a detailed answer..."
            value={answer}
          />
        </div>

        <div>
          <Label htmlFor="category">Category</Label>
          <Input
            id="category"
            {...register('category')}
            error={errors.category?.message}
            placeholder="e.g., General, Booking, Pricing"
            maxLength={100}
          />
        </div>

        <div className="flex gap-2 pt-4">
          <Button type="submit" loading={addMutation.isPending}>
            Add FAQ
          </Button>
          <Button
            type="button"
            variant="ghost"
            onClick={handleClose}
            disabled={addMutation.isPending}
          >
            Cancel
          </Button>
        </div>
      </form>
    </Modal>
  );
};
