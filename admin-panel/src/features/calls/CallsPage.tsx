import { useState } from 'react';
import { formatDuration } from '@/lib/utils';
import { useCalls, useCallStatistics } from '@/hooks/queries/useCalls';
import { CallStatistics } from '@/components/calls/CallStatistics';
import { CallStatusBadge } from '@/components/calls/CallStatusBadge';
import { CallDetailModal } from '@/components/calls/CallDetailModal';
import { Spinner } from '@/components/ui/Spinner';
import { format } from 'date-fns';
import type { CallStatus } from '@/api/types';

/**
 * Call History Page
 * Display paginated list of calls with filtering, statistics, and detail modal
 */
export const CallsPage = () => {
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<CallStatus | ''>('');
  const [startDate, setStartDate] = useState<string>('');
  const [endDate, setEndDate] = useState<string>('');
  const [selectedCallId, setSelectedCallId] = useState<string | null>(null);

  const { data: stats, isLoading: statsLoading } = useCallStatistics();
  const { data, isLoading, isFetching } = useCalls({
    page,
    size: 20,
    status: statusFilter || undefined,
    startDate: startDate || undefined,
    endDate: endDate || undefined,
  });

  const handleClearFilters = () => {
    setStatusFilter('');
    setStartDate('');
    setEndDate('');
    setPage(0);
  };

  const handleFilterChange = () => {
    // Reset to first page when filters change
    setPage(0);
  };


  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold text-foreground">Call History</h1>
        <p className="mt-2 text-muted-foreground">View and manage call records</p>
      </div>

      {/* Statistics */}
      {statsLoading ? (
        <div className="flex justify-center py-8">
          <Spinner size="lg" />
        </div>
      ) : stats ? (
        <CallStatistics statistics={stats} />
      ) : null}

      {/* Filters */}
      <div className="rounded-lg border border-border bg-card p-4">
        <div className="flex flex-wrap gap-4">
          {/* Status Filter */}
          <div className="flex-1 min-w-[200px]">
            <label className="mb-2 block text-sm font-medium text-foreground">Status</label>
            <select
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value as CallStatus | '');
                handleFilterChange();
              }}
              className="w-full rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground focus:border-primary focus:outline-none focus:ring-1 focus:ring-primary"
            >
              <option value="">All Statuses</option>
              <option value="COMPLETED">Completed</option>
              <option value="FAILED">Failed</option>
              <option value="IN_PROGRESS">In Progress</option>
              <option value="NO_ANSWER">No Answer</option>
              <option value="INITIATED">Initiated</option>
              <option value="CANCELED">Canceled</option>
            </select>
          </div>

          {/* Start Date */}
          <div className="flex-1 min-w-[200px]">
            <label className="mb-2 block text-sm font-medium text-foreground">From</label>
            <input
              type="date"
              value={startDate}
              onChange={(e) => {
                setStartDate(e.target.value);
                handleFilterChange();
              }}
              className="w-full rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground focus:border-primary focus:outline-none focus:ring-1 focus:ring-primary"
            />
          </div>

          {/* End Date */}
          <div className="flex-1 min-w-[200px]">
            <label className="mb-2 block text-sm font-medium text-foreground">To</label>
            <input
              type="date"
              value={endDate}
              onChange={(e) => {
                setEndDate(e.target.value);
                handleFilterChange();
              }}
              className="w-full rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground focus:border-primary focus:outline-none focus:ring-1 focus:ring-primary"
            />
          </div>

          {/* Clear Button */}
          <div className="flex items-end">
            <button
              onClick={handleClearFilters}
              className="rounded-md border border-border bg-background px-4 py-2 text-sm font-medium text-foreground hover:bg-accent"
            >
              Clear Filters
            </button>
          </div>
        </div>
      </div>

      {/* Calls Table */}
      <div className="relative rounded-lg border border-border bg-card">
        {isFetching && !isLoading && (
          <div className="absolute inset-0 z-10 flex items-center justify-center rounded-lg bg-background/50">
            <Spinner size="md" />
          </div>
        )}
        {isLoading ? (
          <div className="flex justify-center py-12">
            <Spinner size="lg" />
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead className="border-b border-border bg-muted/50">
                <tr>
                  <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Date
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Caller ID
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Direction
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Status
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Duration
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {data?.calls.length === 0 && (
                  <tr>
                    <td colSpan={6} className="px-6 py-8 text-center text-muted-foreground">
                      No calls found
                    </td>
                  </tr>
                )}
                {data?.calls.map((call) => (
                  <tr key={call.id} className="hover:bg-muted/50">
                    <td className="whitespace-nowrap px-6 py-4 text-sm text-foreground">
                      {format(new Date(call.startedAt), 'MMM dd, yyyy HH:mm')}
                    </td>
                    <td className="whitespace-nowrap px-6 py-4 text-sm text-foreground">
                      {call.callerId}
                    </td>
                    <td className="whitespace-nowrap px-6 py-4 text-sm">
                      <span
                        className={`inline-flex rounded-full px-2 py-1 text-xs font-semibold ${
                          call.direction === 'INBOUND'
                            ? 'bg-blue-100 text-blue-800'
                            : 'bg-green-100 text-green-800'
                        }`}
                      >
                        {call.direction}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-6 py-4 text-sm">
                      <CallStatusBadge status={call.status} />
                    </td>
                    <td className="whitespace-nowrap px-6 py-4 text-sm text-foreground">
                      {formatDuration(call.duration)}
                    </td>
                    <td className="whitespace-nowrap px-6 py-4 text-sm">
                      <button
                        onClick={() => setSelectedCallId(call.id)}
                        className="text-primary hover:text-primary/80 font-medium"
                      >
                        View Details
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* Pagination */}
        {data && data.totalPages > 1 && (
          <div className="flex items-center justify-between border-t border-border px-6 py-4">
            <div className="text-sm text-muted-foreground">
              Page {page + 1} of {data.totalPages} (Total: {data.totalElements} calls)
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

      {/* Call Detail Modal */}
      {selectedCallId && (
        <CallDetailModal callId={selectedCallId} onClose={() => setSelectedCallId(null)} />
      )}
    </div>
  );
};
