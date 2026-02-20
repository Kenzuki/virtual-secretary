import React, { useState } from 'react';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { TenantConfiguration } from '@/api/types';
import { voiceConfigSchema, type VoiceConfigForm } from '@/features/tenants/schemas';
import { useUpdateTenant } from '@/hooks/queries/useTenants';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Button } from '@/components/ui/Button';
import { Label } from '@/components/ui/Label';
import { Textarea } from '@/components/ui/Textarea';
import { Select } from '@/components/ui/Select';
import { AVAILABLE_VOICES, getVoiceLabel, findVoiceById } from '@/constants/voices';

interface VoiceConfigSectionProps {
  tenant: TenantConfiguration;
}

export const VoiceConfigSection: React.FC<VoiceConfigSectionProps> = ({ tenant }) => {
  const [isEditing, setIsEditing] = useState(false);
  const { showToast } = useToast();
  const updateMutation = useUpdateTenant();

  const {
    register,
    handleSubmit,
    formState: { errors },
    reset,
    control,
    watch,
  } = useForm<VoiceConfigForm>({
    resolver: zodResolver(voiceConfigSchema),
    defaultValues: {
      voiceId: tenant.voiceSettings.voiceId,
      greetingMessage: tenant.greetingMessage || '',
      customSystemPrompt: tenant.customSystemPrompt || '',
    },
  });

  const greetingMessage = watch('greetingMessage');
  const customSystemPrompt = watch('customSystemPrompt');

  const onSubmit = async (data: VoiceConfigForm) => {
    try {
      await updateMutation.mutateAsync({
        voiceId: data.voiceId,
        greetingMessage: data.greetingMessage || undefined,
        customSystemPrompt: data.customSystemPrompt || undefined,
      });
      showToast({ type: 'success', message: 'Voice configuration updated successfully' });
      setIsEditing(false);
    } catch (error) {
      showToast({ type: 'error', message: getErrorMessage(error, 'Failed to update voice configuration') });
    }
  };

  const handleCancel = () => {
    reset();
    setIsEditing(false);
  };

  const currentVoice = findVoiceById(tenant.voiceSettings.voiceId);

  if (!isEditing) {
    return (
      <div className="rounded-lg border border-border bg-card p-6">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="text-lg font-semibold">Voice Configuration</h3>
          <Button variant="secondary" size="sm" onClick={() => setIsEditing(true)}>
            Edit
          </Button>
        </div>
        <div className="space-y-3">
          <div>
            <p className="text-sm font-medium text-muted-foreground">Voice</p>
            <p className="text-base">
              {currentVoice ? getVoiceLabel(currentVoice) : tenant.voiceSettings.voiceId}
            </p>
          </div>
          {tenant.greetingMessage && (
            <div>
              <p className="text-sm font-medium text-muted-foreground">Greeting Message</p>
              <p className="text-base">{tenant.greetingMessage}</p>
            </div>
          )}
          {tenant.customSystemPrompt && (
            <div>
              <p className="text-sm font-medium text-muted-foreground">Custom System Prompt</p>
              <p className="text-base whitespace-pre-wrap">{tenant.customSystemPrompt}</p>
            </div>
          )}
        </div>
      </div>
    );
  }

  const voiceOptions = AVAILABLE_VOICES.map((voice) => ({
    value: voice.id,
    label: getVoiceLabel(voice),
  }));

  return (
    <div className="rounded-lg border border-border bg-card p-6">
      <div className="mb-4">
        <h3 className="text-lg font-semibold">Edit Voice Configuration</h3>
      </div>
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        <div>
          <Label htmlFor="voiceId" required>
            Voice
          </Label>
          <Controller
            name="voiceId"
            control={control}
            render={({ field }) => (
              <Select
                {...field}
                id="voiceId"
                options={voiceOptions}
                error={errors.voiceId?.message}
              />
            )}
          />
        </div>

        <div>
          <Label htmlFor="greetingMessage">Greeting Message</Label>
          <Textarea
            id="greetingMessage"
            {...register('greetingMessage')}
            error={errors.greetingMessage?.message}
            maxLength={500}
            showCounter
            rows={3}
            placeholder="e.g., Hello! Thank you for calling. How can I help you today?"
            value={greetingMessage || ''}
          />
        </div>

        <div>
          <Label htmlFor="customSystemPrompt">Custom System Prompt</Label>
          <Textarea
            id="customSystemPrompt"
            {...register('customSystemPrompt')}
            error={errors.customSystemPrompt?.message}
            rows={5}
            placeholder="Optional: Customize how the AI assistant behaves"
            value={customSystemPrompt || ''}
          />
          <p className="mt-1 text-xs text-muted-foreground">
            {customSystemPrompt?.length || 0} characters
          </p>
        </div>

        <div className="flex gap-2">
          <Button type="submit" loading={updateMutation.isPending}>
            Save Changes
          </Button>
          <Button
            type="button"
            variant="ghost"
            onClick={handleCancel}
            disabled={updateMutation.isPending}
          >
            Cancel
          </Button>
        </div>
      </form>
    </div>
  );
};
