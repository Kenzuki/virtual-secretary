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
  greetingMessage: string | null;
  customSystemPrompt: string | null;
  monthlyMinutesUsed: number;
  plan: PricingPlan;
  createdAt: string;
  updatedAt: string;
}

export type PricingPlan = 'FREE' | 'BASIC' | 'PRO' | 'ENTERPRISE';

export interface BusinessHours {
  dayOfWeek: DayOfWeek;
  openTime: string | null; // HH:mm format
  closeTime: string | null;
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
  id: string;
  name: string;
  description: string;
  durationMinutes: number;
  price: number;
  currency: string;
  active: boolean;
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
export interface ConversationTurn {
  role: 'USER' | 'ASSISTANT';
  content: string;
  timestamp: string;
  sequenceNumber: number;
}

export interface CallTranscript {
  turns: ConversationTurn[];
  rawTranscript: string | null;
  confidence: number | null;
}

export interface CallResponse {
  id: string;
  tenantId: string;
  twilioCallSid: string;
  callerId: string;
  recipientNumber: string | null;
  direction: 'INBOUND' | 'OUTBOUND';
  status: CallStatus;
  conversationId: string | null;
  recordingUrl: string | null;
  recordingDuration: number | null;
  duration: number | null;
  startedAt: string;
  answeredAt: string | null;
  endedAt: string | null;
  createdAt: string;
  transcript?: CallTranscript | null;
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
  calls: CallResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
  hasPrevious: boolean;
}

export interface TopCaller {
  callerId: string;
  count: number;
}

export interface CallStatisticsResponse {
  totalCalls: number;
  completedCalls: number;
  failedCalls: number;
  noAnswerCalls: number;
  activeCalls: number;
  callsByStatus: Record<string, number>;
  averageDuration: number | null;
  totalDuration: number | null;
  callsWithRecording: number;
  topCallers: TopCaller[];
}

// Knowledge Base
export interface KnowledgeEntryResponse {
  id: string;
  tenantId: string;
  question: string;
  answer: string;
  category: string;
  isActive: boolean;
  hasEmbedding: boolean;
  metadata: string | null;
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
  voiceId?: string;
  greetingMessage?: string;
  customSystemPrompt?: string;
}

export interface CreateKnowledgeEntryRequest {
  question: string;
  answer: string;
  category: string;
  metadata?: string;
}

export interface UpdateKnowledgeEntryRequest {
  question?: string;
  answer?: string;
  category?: string;
  metadata?: string;
}

// Request DTOs
export interface BusinessHoursRequest {
  dayOfWeek: DayOfWeek;
  openTime: string | null;
  closeTime: string | null;
  closed: boolean;
}

export interface ServiceRequest {
  name: string;
  description: string;
  durationMinutes: number;
  price: number;
  currency: string;
  active: boolean;
}

export interface FAQRequest {
  question: string;
  answer: string;
  category?: string | null;
}

// Appointments
export interface ServiceTypeDto {
  name: string;
  durationMinutes: number;
}

export interface TimeSlotDto {
  start: string; // ISO 8601 LocalDateTime
  durationMinutes: number;
  end: string; // ISO 8601 LocalDateTime
}

export type AppointmentStatus =
  | 'SCHEDULED'
  | 'CONFIRMED'
  | 'RESCHEDULED'
  | 'CANCELLED'
  | 'COMPLETED'
  | 'NO_SHOW';

export interface AppointmentResponse {
  id: string;
  tenantId: string;
  customerId: string;
  serviceType: ServiceTypeDto;
  timeSlot: TimeSlotDto;
  status: AppointmentStatus;
  customerName: string | null;
  customerPhone: string | null;
  customerEmail: string | null;
  notes: string | null;
  cancellationReason: string | null;
  sourceCallId: string | null;
  calendarEventId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PagedAppointmentResponse {
  content: AppointmentResponse[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export interface RescheduleAppointmentRequest {
  startTime: string; // ISO 8601 LocalDateTime
  durationMinutes: number;
  reason?: string;
}

export interface CancelAppointmentRequest {
  reason: string;
}

export interface AppointmentStatistics {
  totalAppointments: number;
  upcomingAppointments: number;
  completedAppointments: number;
  cancelledAppointments: number;
}
