import { useState, useCallback } from 'react';
import { useKnowledge, useDeleteKnowledge } from '@/hooks/queries/useKnowledge';
import { useToast } from '@/hooks/useToast';
import { getErrorMessage } from '@/lib/utils';
import { KnowledgeFormModal } from '@/components/knowledge/KnowledgeFormModal';
import { KnowledgeEntryCard } from '@/components/knowledge/KnowledgeEntryCard';
import type { KnowledgeEntryResponse } from '@/api/types';

/**
 * Knowledge Base Page
 * Display paginated list of knowledge entries
 */
export const KnowledgePage = () => {
  const [page, setPage] = useState(0);
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingEntry, setEditingEntry] = useState<KnowledgeEntryResponse | undefined>();
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const { data, isLoading } = useKnowledge({ page, size: 20 });
  const { showToast } = useToast();
  const deleteMutation = useDeleteKnowledge();

  const handleDelete = useCallback(async (entryId: string) => {
    if (window.confirm('Are you sure you want to delete this knowledge entry?')) {
      try {
        setDeletingId(entryId);
        await deleteMutation.mutateAsync(entryId);
        showToast({ type: 'success', message: 'Knowledge entry deleted successfully' });
      } catch (error) {
        showToast({ type: 'error', message: getErrorMessage(error, 'Failed to delete knowledge entry') });
      } finally {
        setDeletingId(null);
      }
    }
  }, [deleteMutation, showToast]);

  const handleEdit = useCallback((entry: KnowledgeEntryResponse) => {
    setEditingEntry(entry);
    setIsModalOpen(true);
  }, []);

  if (isLoading) {
    return (
      <div className="flex h-64 items-center justify-center">
        <div className="text-muted-foreground">Loading...</div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold text-foreground">Knowledge Base</h1>
          <p className="mt-2 text-muted-foreground">Manage knowledge entries for AI assistant</p>
        </div>
        <button
          onClick={() => {
            setEditingEntry(undefined);
            setIsModalOpen(true);
          }}
          className="rounded-md bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground hover:bg-primary/90"
        >
          Add Entry
        </button>
      </div>

      {/* Knowledge Entries Grid */}
      <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-3">
        {data?.content.length === 0 && (
          <div className="col-span-full rounded-lg border border-border bg-card p-8 text-center text-muted-foreground">
            No knowledge entries found
          </div>
        )}
        {data?.content.map((entry) => (
          <KnowledgeEntryCard
            key={entry.id}
            entry={entry}
            onEdit={handleEdit}
            onDelete={handleDelete}
            isDeleting={deleteMutation.isPending && deletingId === entry.id}
          />
        ))}
      </div>

      {/* Pagination */}
      {data && data.totalPages > 1 && (
        <div className="flex items-center justify-between rounded-lg border border-border bg-card px-6 py-4">
          <div className="text-sm text-muted-foreground">
            Page {page + 1} of {data.totalPages}
          </div>
          <div className="flex gap-2">
            <button
              onClick={() => setPage(Math.max(0, page - 1))}
              disabled={page === 0}
              className="rounded-md border border-border bg-background px-3 py-1 text-sm text-foreground hover:bg-accent disabled:opacity-50"
            >
              Previous
            </button>
            <button
              onClick={() => setPage(Math.min(data.totalPages - 1, page + 1))}
              disabled={page >= data.totalPages - 1}
              className="rounded-md border border-border bg-background px-3 py-1 text-sm text-foreground hover:bg-accent disabled:opacity-50"
            >
              Next
            </button>
          </div>
        </div>
      )}

      {/* Knowledge Form Modal */}
      <KnowledgeFormModal
        open={isModalOpen}
        onClose={() => {
          setIsModalOpen(false);
          setEditingEntry(undefined);
        }}
        entry={editingEntry}
      />
    </div>
  );
};
