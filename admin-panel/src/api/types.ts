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
  voiceId?: string;
  greetingMessage?: string;
  customSystemPrompt?: string;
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
