import { memo } from 'react';
import { Button } from '@/components/ui/Button';
import type { KnowledgeEntryResponse } from '@/api/types';

interface KnowledgeEntryCardProps {
  entry: KnowledgeEntryResponse;
  onEdit: (entry: KnowledgeEntryResponse) => void;
  onDelete: (id: string) => void;
  isDeleting: boolean;
}

export const KnowledgeEntryCard = memo(({ entry, onEdit, onDelete, isDeleting }: KnowledgeEntryCardProps) => (
  <div className="rounded-lg border border-border bg-card p-6 hover:shadow-md transition-shadow">
    <div className="flex items-start justify-between">
      <h3 className="font-semibold text-foreground line-clamp-2">{entry.question}</h3>
      <span className="rounded bg-secondary px-2 py-1 text-xs text-secondary-foreground whitespace-nowrap ml-2">
        {entry.category}
      </span>
    </div>

    <p className="mt-2 line-clamp-3 text-sm text-muted-foreground">{entry.answer}</p>

    {/* Status badges */}
    <div className="mt-3 flex gap-2">
      {entry.hasEmbedding && (
        <span className="rounded-full bg-green-100 dark:bg-green-900 px-2 py-1 text-xs text-green-700 dark:text-green-300">
          Embedded
        </span>
      )}
      {!entry.isActive && (
        <span className="rounded-full bg-gray-100 dark:bg-gray-800 px-2 py-1 text-xs text-gray-600 dark:text-gray-400">
          Inactive
        </span>
      )}
    </div>

    {/* Action buttons */}
    <div className="mt-4 flex items-center justify-between">
      <span className="text-xs text-muted-foreground">
        {new Date(entry.createdAt).toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' })}
      </span>
      <div className="flex gap-2">
        <Button
          size="sm"
          variant="ghost"
          onClick={() => onEdit(entry)}
        >
          Edit
        </Button>
        <Button
          size="sm"
          variant="destructive"
          onClick={() => onDelete(entry.id)}
          loading={isDeleting}
        >
          Delete
        </Button>
      </div>
    </div>
  </div>
));

KnowledgeEntryCard.displayName = 'KnowledgeEntryCard';
