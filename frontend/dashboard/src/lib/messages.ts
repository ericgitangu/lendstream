/**
 * Centralized message strings for toasts and user feedback.
 * Maps backend error codes/patterns to friendly user-facing messages.
 */

export const SUCCESS = {
  PAYMENT_RECORDED: (amount: number, remaining: number) =>
    ({ title: `KES ${amount.toLocaleString()} payment recorded`, detail: `Remaining balance: KES ${remaining.toLocaleString()}` }),
  LOAN_FULLY_REPAID: (amount: number) =>
    ({ title: 'Loan fully repaid!', detail: `Final payment of KES ${amount.toLocaleString()} recorded.` }),
  LOAN_APPROVED: (loanId: number, amount: number, rate: number) =>
    ({ title: `Loan #${loanId} approved`, detail: `KES ${amount.toLocaleString()} at ${rate}% interest.` }),
  LOAN_SUBMITTED: (loanId: number) =>
    ({ title: `Loan #${loanId} submitted`, detail: 'Application is being processed.' }),
} as const;

export const WARN = {
  AMOUNT_EXCEEDS_BALANCE: (max: number) =>
    ({ title: 'Amount exceeds balance', detail: `Maximum payment is KES ${max.toLocaleString()}.` }),
  LOAN_AMOUNT_CAPPED: (loanId: number, requested: number, approved: number) =>
    ({ title: `Loan #${loanId} approved (reduced)`, detail: `Approved KES ${approved.toLocaleString()} of requested KES ${requested.toLocaleString()}.` }),
} as const;

export const ERR = {
  INVALID_AMOUNT: { title: 'Invalid amount', detail: 'Please enter a positive payment amount.' },
  NO_CUSTOMER: { title: 'No customer selected', detail: 'Please select a customer before submitting.' },
  AMOUNT_OUT_OF_RANGE: { title: 'Amount out of range', detail: 'Loan amount must be between KES 100 and KES 50,000.' },
  PAYMENT_FAILED: { title: 'Payment failed', detail: '' },
  LOAN_CREATE_FAILED: { title: 'Loan application failed', detail: '' },
  LOAN_NOT_FOUND: { title: 'Loan not found', detail: 'The requested loan could not be loaded.' },
  NETWORK_ERROR: { title: 'Network error', detail: 'Unable to reach the server. Please check your connection.' },
  SERVER_ERROR: { title: 'Server error', detail: 'Something went wrong on our end. Please try again later.' },
  SERVICE_UNAVAILABLE: { title: 'Service unavailable', detail: 'The service is temporarily down. Please try again shortly.' },
  TIMEOUT: { title: 'Request timed out', detail: 'The server took too long to respond. Please try again.' },
  RATE_LIMITED: { title: 'Too many requests', detail: 'You are making requests too fast. Please wait a moment.' },
  FORBIDDEN: { title: 'Access denied', detail: 'You do not have permission to perform this action.' },
  UNAUTHORIZED: { title: 'Session expired', detail: 'Please refresh the page and try again.' },
} as const;

/**
 * Maps backend error response body patterns to friendly messages.
 * Used after HTTP status code matching for more specific messages.
 */
const BODY_PATTERNS: Array<{ pattern: RegExp; title: string }> = [
  { pattern: /exceeds.*remaining|overpay/i, title: 'Payment amount exceeds the remaining balance.' },
  { pattern: /not repayable|cannot.*repay/i, title: 'This loan is not eligible for repayment.' },
  { pattern: /not subscribed/i, title: 'This customer is not yet subscribed to the lending service.' },
  { pattern: /active loan/i, title: 'This customer already has an active loan.' },
  { pattern: /not found/i, title: 'The requested resource was not found.' },
  { pattern: /invalid.*amount|amount.*invalid/i, title: 'The amount provided is invalid.' },
  { pattern: /validation|constraint/i, title: 'Please check your input and try again.' },
];

export interface FriendlyError {
  title: string;
  detail: string;
}

/**
 * Converts an HTTP error into a user-friendly message.
 * Handles status codes 400–599 and pattern-matches response bodies.
 */
export function resolveHttpError(status: number | undefined, bodyMessage?: string): FriendlyError {
  // Try body pattern matching first for specificity
  if (bodyMessage) {
    for (const { pattern, title } of BODY_PATTERNS) {
      if (pattern.test(bodyMessage)) {
        return { title, detail: '' };
      }
    }
  }

  // Fall back to status code
  switch (status) {
    case 400: return { title: 'Bad request', detail: bodyMessage || 'The request was malformed.' };
    case 401: return { ...ERR.UNAUTHORIZED, detail: bodyMessage || ERR.UNAUTHORIZED.detail };
    case 403: return { ...ERR.FORBIDDEN, detail: bodyMessage || ERR.FORBIDDEN.detail };
    case 404: return { title: 'Not found', detail: bodyMessage || 'The requested resource does not exist.' };
    case 409: return { title: 'Conflict', detail: bodyMessage || 'This action conflicts with the current state.' };
    case 422: return { title: 'Validation error', detail: bodyMessage || 'Please check your input.' };
    case 429: return { ...ERR.RATE_LIMITED, detail: bodyMessage || ERR.RATE_LIMITED.detail };
    case 500: return { ...ERR.SERVER_ERROR, detail: bodyMessage || ERR.SERVER_ERROR.detail };
    case 502: return { title: 'Bad gateway', detail: 'A backend service is unreachable. Please try again.' };
    case 503: return { ...ERR.SERVICE_UNAVAILABLE, detail: bodyMessage || ERR.SERVICE_UNAVAILABLE.detail };
    case 504: return { ...ERR.TIMEOUT, detail: bodyMessage || ERR.TIMEOUT.detail };
    default:
      if (status && status >= 400 && status < 500) {
        return { title: 'Request error', detail: bodyMessage || 'The request could not be processed.' };
      }
      if (status && status >= 500) {
        return { title: 'Server error', detail: bodyMessage || 'An unexpected error occurred.' };
      }
      return { ...ERR.NETWORK_ERROR };
  }
}
