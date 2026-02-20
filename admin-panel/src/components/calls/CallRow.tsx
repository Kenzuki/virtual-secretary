import { memo } from 'react';
import { formatDuration, formatDateTime } from '@/lib/utils';
import { CallStatusBadge } from '@/components/calls/CallStatusBadge';
import type { CallResponse } from '@/api/types';

interface CallRowProps {
  call: CallResponse;
  onViewDetails: (id: string) => void;
}

export const CallRow = memo(({ call, onViewDetails }: CallRowProps) => (
  <tr className="hover:bg-muted/50">
    <td className="whitespace-nowrap px-6 py-4 text-sm text-foreground">
      {formatDateTime(call.startedAt)}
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
        onClick={() => onViewDetails(call.id)}
        className="text-primary hover:text-primary/80 font-medium"
      >
        View Details
      </button>
    </td>
  </tr>
));

CallRow.displayName = 'CallRow';
