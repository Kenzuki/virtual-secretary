import type { AppointmentStatistics as Stats } from '@/api/types';

interface AppointmentStatisticsProps {
  statistics: Stats;
}

/**
 * Statistics cards for appointments overview
 */
export const AppointmentStatistics = ({ statistics }: AppointmentStatisticsProps) => {
  return (
    <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-4">
      {/* Total */}
      <div className="rounded-lg border border-border bg-card p-6">
        <div className="text-2xl font-bold text-foreground">
          {statistics.totalAppointments}
        </div>
        <div className="mt-1 text-sm text-muted-foreground">Total Appointments</div>
      </div>

      {/* Upcoming */}
      <div className="rounded-lg border border-blue-200 bg-blue-50 p-6">
        <div className="text-2xl font-bold text-blue-900">
          {statistics.upcomingAppointments}
        </div>
        <div className="mt-1 text-sm text-blue-700">Upcoming</div>
      </div>

      {/* Completed */}
      <div className="rounded-lg border border-green-200 bg-green-50 p-6">
        <div className="text-2xl font-bold text-green-900">
          {statistics.completedAppointments}
        </div>
        <div className="mt-1 text-sm text-green-700">Completed</div>
      </div>

      {/* Cancelled */}
      <div className="rounded-lg border border-red-200 bg-red-50 p-6">
        <div className="text-2xl font-bold text-red-900">
          {statistics.cancelledAppointments}
        </div>
        <div className="mt-1 text-sm text-red-700">Cancelled</div>
      </div>
    </div>
  );
};
