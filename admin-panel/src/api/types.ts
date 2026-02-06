/**
 * TypeScript types matching backend DTOs
 */

// Tenant Configuration
export interface TenantConfiguration {
  id: string;
  companyName: string;
  industry: string | null;
  contactEmail: string;
  contactPhone: string;
  businessHours: BusinessHours[];
  services: ServiceDefinition[];
  faqs: FAQ[];
  calendarIntegration: CalendarIntegration | null;
  voiceSettings: VoiceSettings;
  createdAt: string;
  updatedAt: string;
}

export interface BusinessHours {
  dayOfWeek: DayOfWeek;
  openTime: string; // HH:mm format
  closeTime: string;
  closed: boolean;
}

export type DayOfWeek =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';

export interface ServiceDefinition {
  name: string;
  description: string;
  durationMinutes: number;
  price: number;
  currency: string;
}

export interface FAQ {
  question: string;
  answer: string;
  category: string | null;
}

export interface CalendarIntegration {
  provider: 'GOOGLE_CALENDAR';
  status: 'PENDING' | 'CONNECTED' | 'ERROR';
  calendarId: string | null;
  lastSyncAt: string | null;
  errorMessage: string | null;
}

export interface VoiceSettings {
  voiceId: string;
  language: string;
  temperature: number;
}

// Call History
export interface CallResponse {
  id: string;
  tenantId: string;
  twilioCallSid: string;
  phoneNumber: string;
  direction: 'INBOUND' | 'OUTBOUND';
  status: CallStatus;
  startedAt: string;
  endedAt: string | null;
  durationSeconds: number;
  recordingUrl: string | null;
  summary: string | null;
  createdAt: string;
}

export type CallStatus =
  | 'INITIATED'
  | 'RINGING'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'FAILED'
  | 'BUSY'
  | 'NO_ANSWER'
  | 'CANCELED';

export interface PagedCallResponse {
  content: CallResponse[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

// Knowledge Base
export interface KnowledgeEntryResponse {
  id: string;
  tenantId: string;
  title: string;
  content: string;
  category: string | null;
  tags: string[];
  source: 'MANUAL' | 'IMPORTED' | 'LEARNED';
  createdAt: string;
  updatedAt: string;
}

export interface PagedKnowledgeResponse {
  content: KnowledgeEntryResponse[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

// Create/Update DTOs
export interface UpdateTenantRequest {
  companyName?: string;
  industry?: string;
  contactEmail?: string;
  contactPhone?: string;
  businessHours?: BusinessHours[];
  services?: ServiceDefinition[];
  faqs?: FAQ[];
}

export interface CreateKnowledgeEntryRequest {
  title: string;
  content: string;
  category?: string;
  tags?: string[];
}

export interface UpdateKnowledgeEntryRequest {
  title?: string;
  content?: string;
  category?: string;
  tags?: string[];
}
