interface AudioPlayerProps {
  recordingUrl: string | null;
}

function isSafeAudioUrl(url: string): boolean {
  try {
    const parsed = new URL(url);
    return parsed.protocol === 'https:';
  } catch {
    return false;
  }
}

/**
 * Native HTML5 audio player for call recordings
 */
export const AudioPlayer = ({ recordingUrl }: AudioPlayerProps) => {
  if (!recordingUrl) {
    return (
      <div className="flex items-center justify-center rounded-lg border border-border bg-muted/50 p-8 text-muted-foreground">
        No recording available
      </div>
    );
  }

  if (!isSafeAudioUrl(recordingUrl)) {
    return (
      <div className="flex items-center justify-center rounded-lg border border-border bg-muted/50 p-8 text-muted-foreground">
        Recording URL is invalid
      </div>
    );
  }

  return (
    <div className="space-y-2">
      <audio controls className="w-full">
        <source src={recordingUrl} type="audio/mpeg" />
        <source src={recordingUrl} type="audio/wav" />
        Your browser does not support audio playback.
      </audio>
      <div className="text-xs text-muted-foreground">
        Use the controls above to play the recording
      </div>
    </div>
  );
};
