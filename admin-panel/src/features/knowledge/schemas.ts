import { z } from 'zod';

export const knowledgeEntrySchema = z.object({
  question: z
    .string()
    .min(5, 'Question must be at least 5 characters')
    .max(1000, 'Question cannot exceed 1000 characters'),
  answer: z
    .string()
    .min(5, 'Answer must be at least 5 characters')
    .max(5000, 'Answer cannot exceed 5000 characters'),
  category: z
    .string()
    .min(1, 'Category is required')
    .max(100, 'Category cannot exceed 100 characters'),
  metadata: z
    .string()
    .optional()
    .refine(
      (val) => {
        if (!val || val.trim() === '') return true;
        try {
          JSON.parse(val);
          return true;
        } catch {
          return false;
        }
      },
      { message: 'Must be valid JSON or empty' }
    ),
});

export type KnowledgeEntryForm = z.infer<typeof knowledgeEntrySchema>;
