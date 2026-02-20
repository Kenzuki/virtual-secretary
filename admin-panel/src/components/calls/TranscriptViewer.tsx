import type { CallTranscript } from '@/api/types';

interface TranscriptViewerProps {
  transcript: CallTranscript;
}

/**
 * Displays a conversation transcript in chat-like format
 */
export const TranscriptViewer = ({ transcript }: TranscriptViewerProps) => {
  if (!transcript || transcript.turns.length === 0) {
    return (
      <div className="flex items-center justify-center rounded-lg border border-border bg-muted/50 p-8 text-muted-foreground">
        No transcript available
      </div>
    );
  }

  return (
    <div className="space-y-4 max-h-96 overflow-y-auto rounded-lg border border-border bg-muted/20 p-4">
      {transcript.turns.map((turn) => (
        <div
          key={turn.sequenceNumber}
          className={`flex ${turn.role === 'USER' ? 'justify-start' : 'justify-end'}`}
        >
          <div className="max-w-[80%]">
            <div
              className={`rounded-lg px-4 py-2 ${
                turn.role === 'USER'
                  ? 'bg-blue-100 text-blue-900'
                  : 'bg-gray-100 text-gray-900'
              }`}
            >
              <div className="text-sm font-medium mb-1">
                {turn.role === 'USER' ? 'Caller' : 'Assistant'}
              </div>
              <div className="text-sm whitespace-pre-wrap">{turn.content}</div>
            </div>
            <div className="mt-1 px-2 text-xs text-muted-foreground">
              {new Date(turn.timestamp).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false })}
            </div>
          </div>
        </div>
      ))}
      {transcript.confidence !== null && (
        <div className="mt-4 pt-4 border-t border-border text-xs text-muted-foreground">
          Transcript confidence: {(transcript.confidence * 100).toFixed(0)}%
        </div>
      )}
    </div>
  );
};
