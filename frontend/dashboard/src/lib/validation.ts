import { z } from 'zod';

export const createLoanSchema = z.object({
  customerNumber: z.string().min(1, 'Please select a customer.'),
  amount: z
    .number({ error: 'Enter a valid number.' })
    .min(100, 'Minimum loan amount is KES 100.')
    .max(50_000, 'Maximum loan amount is KES 50,000.'),
});

export type CreateLoanInput = z.infer<typeof createLoanSchema>;

export function repaymentSchema(outstanding: number) {
  return z.object({
    amount: z
      .number({ error: 'Enter a valid number.' })
      .positive('Amount must be greater than zero.')
      .max(outstanding, `Cannot exceed remaining balance of KES ${outstanding.toLocaleString()}.`),
  });
}

export type RepaymentInput = z.infer<ReturnType<typeof repaymentSchema>>;

export interface FieldState {
  value: string;
  error: string | null;
  touched: boolean;
}

/**
 * Validates a single field value against a Zod schema and returns the error.
 * Use for real-time (onChange/onBlur) validation.
 */
export function validateField<T extends z.ZodType>(
  schema: T,
  field: string,
  value: unknown,
): string | null {
  const result = schema.safeParse({ [field]: value });
  if (result.success) return null;
  const fieldError = result.error.issues.find((i) => i.path[0] === field);
  return fieldError?.message ?? null;
}
