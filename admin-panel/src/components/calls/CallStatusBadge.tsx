import type { CallStatus } from '@/api/types';

interface CallStatusBadgeProps {
  status: CallStatus;
}

/**
 * Status badge component for calls
 */
export const CallStatusBadge = ({ status }: CallStatusBadgeProps) => {
  const getStatusColor = (status: CallStatus) => {
    switch (status) {
      case 'COMPLETED':
        return 'bg-green-100 text-green-800';
      case 'FAILED':
        return 'bg-red-100 text-red-800';
      case 'IN_PROGRESS':
        return 'bg-blue-100 text-blue-800';
      case 'NO_ANSWER':
        return 'bg-gray-100 text-gray-800';
      case 'INITIATED':
        return 'bg-yellow-100 text-yellow-800';
      case 'RINGING':
        return 'bg-purple-100 text-purple-800';
      case 'BUSY':
        return 'bg-orange-100 text-orange-800';
      case 'CANCELED':
        return 'bg-red-100 text-red-800';
      default:
        return 'bg-gray-100 text-gray-800';
    }
  };

  return (
    <span
      className={`inline-flex rounded-full px-2 py-1 text-xs font-semibold ${getStatusColor(
        status
      )}`}
    >
      {status.replace('_', ' ')}
    </span>
  );
};
