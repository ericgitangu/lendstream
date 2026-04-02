export type LoanStatus =
  | 'APPLIED'
  | 'SCORING'
  | 'PROCESSING'
  | 'APPROVED'
  | 'REJECTED'
  | 'FAILED'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'DELINQUENT';

export interface Loan {
  loanId: number;
  customerNumber: string;
  customerName: string;
  amount: number;
  approvedAmount: number | null;
  score: number;
  interestRate: number;
  totalRepaid: number;
  dueDate: string | null;
  status: LoanStatus;
  createdAt: string;
  updatedAt: string;
  completedAt: string | null;
}

export interface DailyStats {
  statDate: string;
  totalLoans: number;
  approvedLoans: number;
  rejectedLoans: number;
  totalAmount: number;
  avgScore: number;
  approvalRate: number;
}

export interface Customer360 {
  customerNumber: string;
  customerName: string;
  totalLoans: number;
  activeLoans: number;
  totalBorrowed: number;
  totalRepaid: number;
  avgScore: number;
  lastLoanDate: string;
  lastScore: number;
}

export interface CreateLoanRequest {
  customerNumber: string;
  amount: number;
}

export interface SubscriptionRequest {
  customerNumber: string;
  fullName: string;
  email: string;
  phoneNumber: string;
  nationalId: string;
}

export interface LoanSummary {
  totalLoans: number;
  approvedLoans: number;
  rejectedLoans: number;
  processingLoans: number;
  completedLoans: number;
  appliedLoans: number;
  totalAmount: number;
  approvalRate: number;
  avgScore: number;
}

export interface LoanEvent {
  id: number;
  loanId: number;
  eventType: string;
  detail: string;
  amount: number | null;
  createdAt: string;
}

/** Display-only timeline entry derived from LoanEvent */
export interface TimelineEntry {
  timestamp: string;
  event: string;
  detail: string;
}

export interface TopUpEligibility {
  eligible: boolean;
  parentLoanId: number | null;
  maxTopUpAmount: number | null;
  repaidAmount: number | null;
  repaymentPercentage: number;
  reason: string | null;
}

export interface RepaymentRecord {
  id: number;
  loanId: number;
  amount: number;
  late: boolean;
  paidAt: string;
  totalRepaid: number;
  remainingBalance: number;
  fullyRepaid: boolean;
}
