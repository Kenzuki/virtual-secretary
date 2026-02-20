import React, { useState } from 'react';
import type { TenantConfiguration } from '@/api/types';
import { useRemoveFAQ } from '@/hooks/queries/useTenants';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { Button } from '@/components/ui/Button';
import { Table, TableRow, TableCell } from '@/components/ui/Table';
import { FAQFormModal } from './FAQFormModal';

interface FAQsSectionProps {
  tenant: TenantConfiguration;
}

export const FAQsSection: React.FC<FAQsSectionProps> = ({ tenant }) => {
  const [isModalOpen, setIsModalOpen] = useState(false);
  const { showToast } = useToast();
  const removeMutation = useRemoveFAQ();

  const handleDelete = async (question: string) => {
    if (window.confirm(`Are you sure you want to delete this FAQ?`)) {
      try {
        await removeMutation.mutateAsync({ tenantId: tenant.id, question });
        showToast({ type: 'success', message: 'FAQ deleted successfully' });
      } catch (error) {
        showToast({ type: 'error', message: getErrorMessage(error, 'Failed to delete FAQ') });
      }
    }
  };

  return (
    <>
      <div className="rounded-lg border border-border bg-card p-6">
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h3 className="text-lg font-semibold">FAQs</h3>
            <p className="text-sm text-muted-foreground mt-1">
              Frequently asked questions to help your customers
            </p>
          </div>
          <Button size="sm" onClick={() => setIsModalOpen(true)}>
            Add FAQ
          </Button>
        </div>

        {tenant.faqs.length === 0 ? (
          <div className="text-center py-8 text-muted-foreground">
            <p>No FAQs added yet. Click "Add FAQ" to get started.</p>
          </div>
        ) : (
          <Table headers={['Question', 'Answer', 'Category', 'Actions']}>
            {tenant.faqs.map((faq, index) => (
              <TableRow key={index}>
                <TableCell>
                  <span className="font-medium">{faq.question}</span>
                </TableCell>
                <TableCell>
                  <span className="text-sm text-muted-foreground">
                    {faq.answer.length > 100
                      ? faq.answer.substring(0, 100) + '...'
                      : faq.answer}
                  </span>
                </TableCell>
                <TableCell>
                  {faq.category ? (
                    <span className="inline-flex items-center rounded-full bg-primary/10 px-2 py-1 text-xs font-medium text-primary">
                      {faq.category}
                    </span>
                  ) : (
                    <span className="text-sm text-muted-foreground">—</span>
                  )}
                </TableCell>
                <TableCell>
                  <Button
                    variant="destructive"
                    size="sm"
                    onClick={() => handleDelete(faq.question)}
                    loading={removeMutation.isPending}
                  >
                    Delete
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </Table>
        )}
      </div>

      <FAQFormModal open={isModalOpen} onClose={() => setIsModalOpen(false)} tenantId={tenant.id} />
    </>
  );
};
