import { z } from 'zod';

// Company Details Schema
export const companyDetailsSchema = z.object({
  companyName: z
    .string()
    .min(2, 'Must be at least 2 characters')
    .max(200, 'Must not exceed 200 characters'),
  industry: z.string().optional().nullable(),
  contactEmail: z.string().email('Invalid email').optional().nullable(),
  contactPhone: z
    .string()
    .regex(/^\+?[1-9]\d{1,14}$/, 'Invalid phone (E.164 format)')
    .optional()
    .nullable(),
});

// Voice Configuration Schema
export const voiceConfigSchema = z.object({
  voiceId: z.string().min(1, 'Voice is required'),
  greetingMessage: z.string().max(500, 'Max 500 characters').optional().nullable(),
  customSystemPrompt: z.string().optional().nullable(),
});

// Business Hours Schema
export const businessHoursSchema = z
  .object({
    dayOfWeek: z.enum([
      'MONDAY',
      'TUESDAY',
      'WEDNESDAY',
      'THURSDAY',
      'FRIDAY',
      'SATURDAY',
      'SUNDAY',
    ]),
    closed: z.boolean(),
    openTime: z
      .string()
      .regex(/^([0-1][0-9]|2[0-3]):[0-5][0-9]$/, 'Invalid time (use HH:mm format)')
      .optional()
      .nullable(),
    closeTime: z
      .string()
      .regex(/^([0-1][0-9]|2[0-3]):[0-5][0-9]$/, 'Invalid time (use HH:mm format)')
      .optional()
      .nullable(),
  })
  .refine(
    (data) => {
      if (data.closed) return true;
      return data.openTime && data.closeTime;
    },
    { message: 'Open and close times are required when not closed' }
  )
  .refine(
    (data) => {
      if (data.closed || !data.openTime || !data.closeTime) return true;
      return data.closeTime > data.openTime;
    },
    { message: 'Close time must be after open time' }
  );

// Service Schema
export const serviceSchema = z.object({
  name: z.string().min(2, 'Must be at least 2 characters').max(200, 'Max 200 characters'),
  description: z.string().max(1000, 'Max 1000 characters').optional().nullable(),
  durationMinutes: z
    .number({ invalid_type_error: 'Must be a number' })
    .int('Must be a whole number')
    .min(1, 'Must be at least 1 minute')
    .max(480, 'Max 480 minutes (8 hours)'),
  price: z
    .number({ invalid_type_error: 'Must be a number' })
    .min(0, 'Must be 0 or greater')
    .max(999999.99, 'Max 999999.99'),
  currency: z.string().length(3, 'Must be 3-letter currency code'),
  active: z.boolean(),
});

// FAQ Schema
export const faqSchema = z.object({
  question: z.string().min(5, 'Must be at least 5 characters').max(500, 'Max 500 characters'),
  answer: z.string().min(5, 'Must be at least 5 characters').max(2000, 'Max 2000 characters'),
  category: z.string().max(100, 'Max 100 characters').optional().nullable(),
});

// Type inference
export type CompanyDetailsForm = z.infer<typeof companyDetailsSchema>;
export type VoiceConfigForm = z.infer<typeof voiceConfigSchema>;
export type BusinessHoursForm = z.infer<typeof businessHoursSchema>;
export type ServiceForm = z.infer<typeof serviceSchema>;
export type FAQForm = z.infer<typeof faqSchema>;
