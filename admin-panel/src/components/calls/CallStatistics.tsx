import type { CallStatisticsResponse } from '@/api/types';

interface CallStatisticsProps {
  statistics: CallStatisticsResponse;
}

/**
 * Statistics cards for calls overview
 */
export const CallStatistics = ({ statistics }: CallStatisticsProps) => {
  return (
    <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-4">
      {/* Total */}
      <div className="rounded-lg border border-border bg-card p-6">
        <div className="text-2xl font-bold text-foreground">
          {statistics.totalCalls}
        </div>
        <div className="mt-1 text-sm text-muted-foreground">Total Calls</div>
      </div>

      {/* Completed */}
      <div className="rounded-lg border border-green-200 bg-green-50 p-6">
        <div className="text-2xl font-bold text-green-900">
          {statistics.completedCalls}
        </div>
        <div className="mt-1 text-sm text-green-700">Completed</div>
      </div>

      {/* Failed */}
      <div className="rounded-lg border border-red-200 bg-red-50 p-6">
        <div className="text-2xl font-bold text-red-900">
          {statistics.failedCalls}
        </div>
        <div className="mt-1 text-sm text-red-700">Failed</div>
      </div>

      {/* Active */}
      <div className="rounded-lg border border-blue-200 bg-blue-50 p-6">
        <div className="text-2xl font-bold text-blue-900">
          {statistics.activeCalls}
        </div>
        <div className="mt-1 text-sm text-blue-700">Active</div>
      </div>
    </div>
  );
};
