import { useState } from 'react';
import { useKnowledge } from '@/hooks/queries/useKnowledge';
import { format } from 'date-fns';

/**
 * Knowledge Base Page
 * Display paginated list of knowledge entries
 */
export const KnowledgePage = () => {
  const [page, setPage] = useState(0);
  const { data, isLoading } = useKnowledge({ page, size: 20 });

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
        <button className="rounded-md bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground hover:bg-primary/90">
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
          <div
            key={entry.id}
            className="rounded-lg border border-border bg-card p-6 hover:shadow-md transition-shadow"
          >
            <div className="flex items-start justify-between">
              <h3 className="font-semibold text-foreground">{entry.title}</h3>
              {entry.category && (
                <span className="rounded bg-secondary px-2 py-1 text-xs text-secondary-foreground">
                  {entry.category}
                </span>
              )}
            </div>
            <p className="mt-2 line-clamp-3 text-sm text-muted-foreground">{entry.content}</p>
            {entry.tags.length > 0 && (
              <div className="mt-4 flex flex-wrap gap-2">
                {entry.tags.map((tag) => (
                  <span
                    key={tag}
                    className="rounded-full bg-accent px-2 py-1 text-xs text-accent-foreground"
                  >
                    {tag}
                  </span>
                ))}
              </div>
            )}
            <div className="mt-4 flex items-center justify-between text-xs text-muted-foreground">
              <span>Source: {entry.source}</span>
              <span>{format(new Date(entry.createdAt), 'MMM dd, yyyy')}</span>
            </div>
          </div>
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
    </div>
  );
};
