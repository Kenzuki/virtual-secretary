/**
 * Hardcoded list of available ElevenLabs voices for MVP
 */

export interface Voice {
  id: string;
  name: string;
  accent: string;
  gender: string;
}

export const AVAILABLE_VOICES: Voice[] = [
  { id: 'EXAVITQu4vr4xnSDxMaL', name: 'Sarah', accent: 'American', gender: 'Female' },
  { id: '21m00Tcm4TlvDq8ikWAM', name: 'Rachel', accent: 'American', gender: 'Female' },
  { id: 'AZnzlk1XvdvUeBnXmlld', name: 'Domi', accent: 'American', gender: 'Female' },
  { id: 'pNInz6obpgDQGcFmaJgB', name: 'Adam', accent: 'American', gender: 'Male' },
  { id: 'onwK4e9ZLuTAKqWW03F9', name: 'Antoni', accent: 'British', gender: 'Male' },
  { id: 'ErXwobaYiN019PkySvjV', name: 'Josh', accent: 'American', gender: 'Male' },
  { id: 'VR6AewLTigWG4xSOukaG', name: 'Arnold', accent: 'American', gender: 'Male' },
  { id: 'MF3mGyEYCl7XYWbV9V6O', name: 'Elli', accent: 'American', gender: 'Female' },
  { id: 'TxGEqnHWrfWFTfGW9XjX', name: 'Bella', accent: 'American', gender: 'Female' },
  { id: 'pFZP5JQG7iQjIQuC4Bku', name: 'Lily', accent: 'British', gender: 'Female' },
];

/**
 * Get voice display label
 */
export const getVoiceLabel = (voice: Voice): string => {
  return `${voice.name} (${voice.gender}, ${voice.accent})`;
};

/**
 * Find voice by ID
 */
export const findVoiceById = (voiceId: string): Voice | undefined => {
  return AVAILABLE_VOICES.find((v) => v.id === voiceId);
};
