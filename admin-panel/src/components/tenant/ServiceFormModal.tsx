import React from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { serviceSchema, type ServiceForm } from '@/features/tenants/schemas';
import { useAddService } from '@/hooks/queries/useTenants';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Modal } from '@/components/ui/Modal';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Label } from '@/components/ui/Label';
import { Textarea } from '@/components/ui/Textarea';

interface ServiceFormModalProps {
  open: boolean;
  onClose: () => void;
  tenantId: string;
}

export const ServiceFormModal: React.FC<ServiceFormModalProps> = ({ open, onClose, tenantId }) => {
  const { showToast } = useToast();
  const addMutation = useAddService();

  const {
    register,
    handleSubmit,
    formState: { errors },
    reset,
  } = useForm<ServiceForm>({
    resolver: zodResolver(serviceSchema),
    defaultValues: {
      name: '',
      description: '',
      durationMinutes: 30,
      price: 0,
      currency: 'USD',
      active: true,
    },
  });

  const onSubmit = async (data: ServiceForm) => {
    try {
      await addMutation.mutateAsync({
        tenantId,
        data: {
          name: data.name,
          description: data.description || '',
          durationMinutes: data.durationMinutes,
          price: data.price,
          currency: data.currency,
          active: data.active,
        },
      });
      showToast({ type: 'success', message: 'Service added successfully' });
      reset();
      onClose();
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to add service') });
    }
  };

  const handleClose = () => {
    reset();
    onClose();
  };

  return (
    <Modal open={open} onClose={handleClose} title="Add Service">
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        <div>
          <Label htmlFor="name" required>
            Service Name
          </Label>
          <Input
            id="name"
            {...register('name')}
            error={errors.name?.message}
            placeholder="e.g., Haircut"
            autoFocus
          />
        </div>

        <div>
          <Label htmlFor="description">Description</Label>
          <Textarea
            id="description"
            {...register('description')}
            error={errors.description?.message}
            rows={3}
            maxLength={1000}
            showCounter
            placeholder="Brief description of the service"
          />
        </div>

        <div className="grid grid-cols-2 gap-4">
          <div>
            <Label htmlFor="durationMinutes" required>
              Duration (minutes)
            </Label>
            <Input
              id="durationMinutes"
              type="number"
              {...register('durationMinutes', { valueAsNumber: true })}
              error={errors.durationMinutes?.message}
              placeholder="30"
            />
          </div>

          <div>
            <Label htmlFor="price" required>
              Price
            </Label>
            <Input
              id="price"
              type="number"
              step="0.01"
              {...register('price', { valueAsNumber: true })}
              error={errors.price?.message}
              placeholder="50.00"
            />
          </div>
        </div>

        <div>
          <Label htmlFor="currency" required>
            Currency
          </Label>
          <Input
            id="currency"
            {...register('currency')}
            error={errors.currency?.message}
            placeholder="USD"
            maxLength={3}
          />
        </div>

        <div className="flex items-center gap-2">
          <input type="checkbox" id="active" {...register('active')} className="h-4 w-4" />
          <Label htmlFor="active">Active (available for booking)</Label>
        </div>

        <div className="flex gap-2 pt-4">
          <Button type="submit" loading={addMutation.isPending}>
            Add Service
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
