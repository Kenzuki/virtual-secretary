import { useCall } from '@/hooks/queries/useCalls';
import { Modal } from '@/components/ui/Modal';
import { Spinner } from '@/components/ui/Spinner';
import { CallStatusBadge } from './CallStatusBadge';
import { TranscriptViewer } from './TranscriptViewer';
import { AudioPlayer } from './AudioPlayer';
import { format } from 'date-fns';

interface CallDetailModalProps {
  callId: string;
  onClose: () => void;
}

/**
 * Modal to display call details with transcript and recording
 */
export const CallDetailModal = ({ callId, onClose }: CallDetailModalProps) => {
  const { data: call, isLoading } = useCall(callId);

  const formatDuration = (seconds: number | null) => {
    if (!seconds) return 'N/A';
    const minutes = Math.floor(seconds / 60);
    const secs = seconds % 60;
    return `${minutes}:${secs.toString().padStart(2, '0')}`;
  };

  return (
    <Modal open={true} onClose={onClose} title="Call Details">
      {isLoading && (
        <div className="flex justify-center py-8">
          <Spinner size="lg" />
        </div>
      )}

      {call && (
        <div className="space-y-6">
          {/* Metadata Section */}
          <div className="space-y-4">
            {/* Status */}
            <div>
              <label className="text-sm font-medium text-muted-foreground">Status</label>
              <div className="mt-1">
                <CallStatusBadge status={call.status} />
              </div>
            </div>

            {/* Phone Number */}
            <div>
              <label className="text-sm font-medium text-muted-foreground">Caller ID</label>
              <div className="mt-1 text-foreground">{call.callerId}</div>
            </div>

            {/* Direction */}
            <div>
              <label className="text-sm font-medium text-muted-foreground">Direction</label>
              <div className="mt-1 text-foreground">{call.direction}</div>
            </div>

            {/* Duration */}
            <div>
              <label className="text-sm font-medium text-muted-foreground">Duration</label>
              <div className="mt-1 text-foreground">{formatDuration(call.duration)}</div>
            </div>

            {/* Started At */}
            <div>
              <label className="text-sm font-medium text-muted-foreground">Started At</label>
              <div className="mt-1 text-foreground">
                {format(new Date(call.startedAt), 'MMMM dd, yyyy HH:mm:ss')}
              </div>
            </div>

            {/* Ended At */}
            {call.endedAt && (
              <div>
                <label className="text-sm font-medium text-muted-foreground">Ended At</label>
                <div className="mt-1 text-foreground">
                  {format(new Date(call.endedAt), 'MMMM dd, yyyy HH:mm:ss')}
                </div>
              </div>
            )}
          </div>

          {/* Transcript Section */}
          {call.transcript && call.transcript.turns.length > 0 && (
            <div>
              <h3 className="mb-3 text-sm font-semibold text-foreground">Conversation</h3>
              <TranscriptViewer transcript={call.transcript} />
            </div>
          )}

          {/* Recording Section */}
          <div>
            <h3 className="mb-3 text-sm font-semibold text-foreground">Recording</h3>
            <AudioPlayer recordingUrl={call.recordingUrl} />
          </div>

          {/* Footer */}
          <div className="flex justify-end border-t border-border pt-4">
            <button
              onClick={onClose}
              className="rounded-md border border-border bg-background px-4 py-2 text-sm font-medium text-foreground hover:bg-accent"
            >
              Close
            </button>
          </div>
        </div>
      )}
    </Modal>
  );
};
