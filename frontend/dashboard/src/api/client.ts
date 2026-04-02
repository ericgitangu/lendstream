import axios from 'axios';
import type { Loan, DailyStats, LoanSummary, Customer360, CreateLoanRequest, RepaymentRecord, LoanEvent, TopUpEligibility } from '../types/loan';
import { resolveHttpError } from '../lib/messages';

const api = axios.create({
  baseURL: '/api/v1',
  headers: {
    'Content-Type': 'application/json',
  },
});

// X-Correlation-ID is generated server-side; sending it from the browser triggers CORS preflight rejection.

// Mock data — returned when the analytics API is unreachable

const MOCK_LOANS: Loan[] = [
  { loanId: 1001, customerNumber: 'CUST-001', customerName: 'Amina Wanjiku', amount: 25000, approvedAmount: 25000, score: 742, interestRate: 12.5, totalRepaid: 10000, dueDate: '2026-05-08T09:16:00Z', status: 'APPROVED', createdAt: '2026-04-08T09:14:00Z', updatedAt: '2026-04-08T09:16:00Z', completedAt: null },
  { loanId: 1002, customerNumber: 'CUST-002', customerName: 'Brian Ochieng', amount: 50000, approvedAmount: null, score: 618, interestRate: 16.0, totalRepaid: 0, dueDate: null, status: 'PROCESSING', createdAt: '2026-04-08T10:30:00Z', updatedAt: '2026-04-08T10:31:00Z', completedAt: null },
  { loanId: 1003, customerNumber: 'CUST-003', customerName: 'Catherine Muthoni', amount: 15000, approvedAmount: 15000, score: 810, interestRate: 10.0, totalRepaid: 15000, dueDate: '2026-05-05T08:00:00Z', status: 'COMPLETED', createdAt: '2026-04-05T08:00:00Z', updatedAt: '2026-04-07T14:00:00Z', completedAt: '2026-04-07T14:00:00Z' },
  { loanId: 1004, customerNumber: 'CUST-004', customerName: 'Daniel Kiprop', amount: 100000, approvedAmount: null, score: 455, interestRate: 22.0, totalRepaid: 0, dueDate: null, status: 'REJECTED', createdAt: '2026-04-07T11:45:00Z', updatedAt: '2026-04-07T11:46:00Z', completedAt: null },
  { loanId: 1005, customerNumber: 'CUST-005', customerName: 'Esther Nyambura', amount: 35000, approvedAmount: 35000, score: 690, interestRate: 14.0, totalRepaid: 5000, dueDate: '2026-05-09T07:22:00Z', status: 'APPROVED', createdAt: '2026-04-09T07:20:00Z', updatedAt: '2026-04-09T07:22:00Z', completedAt: null },
  { loanId: 1006, customerNumber: 'CUST-006', customerName: 'Felix Kamau', amount: 80000, approvedAmount: null, score: 580, interestRate: 18.0, totalRepaid: 0, dueDate: null, status: 'APPLIED', createdAt: '2026-04-10T06:00:00Z', updatedAt: '2026-04-10T06:00:00Z', completedAt: null },
  { loanId: 1007, customerNumber: 'CUST-001', customerName: 'Amina Wanjiku', amount: 40000, approvedAmount: 40000, score: 750, interestRate: 12.0, totalRepaid: 40000, dueDate: '2026-04-20T10:00:00Z', status: 'COMPLETED', createdAt: '2026-03-20T10:00:00Z', updatedAt: '2026-04-01T09:00:00Z', completedAt: '2026-04-01T09:00:00Z' },
  { loanId: 1008, customerNumber: 'CUST-007', customerName: 'Grace Akinyi', amount: 20000, approvedAmount: 20000, score: 720, interestRate: 13.0, totalRepaid: 0, dueDate: '2026-05-09T14:02:00Z', status: 'APPROVED', createdAt: '2026-04-09T14:00:00Z', updatedAt: '2026-04-09T14:02:00Z', completedAt: null },
  { loanId: 1009, customerNumber: 'CUST-008', customerName: 'Hassan Mwangi', amount: 60000, approvedAmount: null, score: 510, interestRate: 19.5, totalRepaid: 0, dueDate: null, status: 'REJECTED', createdAt: '2026-04-06T16:30:00Z', updatedAt: '2026-04-06T16:31:00Z', completedAt: null },
  { loanId: 1010, customerNumber: 'CUST-009', customerName: 'Irene Chebet', amount: 45000, approvedAmount: null, score: 665, interestRate: 15.0, totalRepaid: 0, dueDate: null, status: 'SCORING', createdAt: '2026-04-10T08:15:00Z', updatedAt: '2026-04-10T08:15:00Z', completedAt: null },
  { loanId: 1011, customerNumber: 'CUST-010', customerName: 'James Otieno', amount: 12000, approvedAmount: 12000, score: 795, interestRate: 10.5, totalRepaid: 12000, dueDate: '2026-04-28T09:00:00Z', status: 'COMPLETED', createdAt: '2026-03-28T09:00:00Z', updatedAt: '2026-04-04T12:00:00Z', completedAt: '2026-04-04T12:00:00Z' },
  { loanId: 1012, customerNumber: 'CUST-003', customerName: 'Catherine Muthoni', amount: 30000, approvedAmount: 30000, score: 805, interestRate: 10.5, totalRepaid: 0, dueDate: '2026-05-10T09:02:00Z', status: 'APPROVED', createdAt: '2026-04-10T09:00:00Z', updatedAt: '2026-04-10T09:02:00Z', completedAt: null },
];

function computeSummary(loans: Loan[]): LoanSummary {
  const approved = loans.filter((l) => l.status === 'APPROVED').length;
  const rejected = loans.filter((l) => l.status === 'REJECTED').length;
  const processing = loans.filter((l) => l.status === 'PROCESSING' || l.status === 'SCORING').length;
  const completed = loans.filter((l) => l.status === 'COMPLETED').length;
  const applied = loans.filter((l) => l.status === 'APPLIED').length;
  const totalAmount = loans.reduce((s, l) => s + l.amount, 0);
  const avgScore = loans.length ? Math.round(loans.reduce((s, l) => s + l.score, 0) / loans.length) : 0;
  return {
    totalLoans: loans.length,
    approvedLoans: approved,
    rejectedLoans: rejected,
    processingLoans: processing,
    completedLoans: completed,
    appliedLoans: applied,
    totalAmount,
    approvalRate: loans.length ? Math.round(((approved + completed) / loans.length) * 100) : 0,
    avgScore,
  };
}

const MOCK_DAILY_STATS: DailyStats[] = [
  { statDate: '2026-04-04', totalLoans: 8, approvedLoans: 5, rejectedLoans: 2, totalAmount: 320000, avgScore: 685, approvalRate: 62.5 },
  { statDate: '2026-04-05', totalLoans: 12, approvedLoans: 8, rejectedLoans: 3, totalAmount: 480000, avgScore: 710, approvalRate: 66.7 },
  { statDate: '2026-04-06', totalLoans: 6, approvedLoans: 3, rejectedLoans: 2, totalAmount: 210000, avgScore: 640, approvalRate: 50.0 },
  { statDate: '2026-04-07', totalLoans: 15, approvedLoans: 10, rejectedLoans: 3, totalAmount: 600000, avgScore: 720, approvalRate: 66.7 },
  { statDate: '2026-04-08', totalLoans: 10, approvedLoans: 7, rejectedLoans: 2, totalAmount: 400000, avgScore: 695, approvalRate: 70.0 },
  { statDate: '2026-04-09', totalLoans: 14, approvedLoans: 9, rejectedLoans: 4, totalAmount: 560000, avgScore: 705, approvalRate: 64.3 },
  { statDate: '2026-04-10', totalLoans: 11, approvedLoans: 7, rejectedLoans: 2, totalAmount: 440000, avgScore: 700, approvalRate: 63.6 },
];

const MOCK_CUSTOMERS: Customer360[] = [
  { customerNumber: 'CUST-001', customerName: 'Amina Wanjiku', totalLoans: 3, activeLoans: 1, totalBorrowed: 90000, totalRepaid: 42000, avgScore: 746, lastLoanDate: '2026-04-08', lastScore: 742 },
  { customerNumber: 'CUST-002', customerName: 'Brian Ochieng', totalLoans: 1, activeLoans: 1, totalBorrowed: 50000, totalRepaid: 0, avgScore: 618, lastLoanDate: '2026-04-08', lastScore: 618 },
  { customerNumber: 'CUST-003', customerName: 'Catherine Muthoni', totalLoans: 2, activeLoans: 1, totalBorrowed: 45000, totalRepaid: 15000, avgScore: 808, lastLoanDate: '2026-04-10', lastScore: 805 },
  { customerNumber: 'CUST-004', customerName: 'Daniel Kiprop', totalLoans: 1, activeLoans: 0, totalBorrowed: 0, totalRepaid: 0, avgScore: 455, lastLoanDate: '2026-04-07', lastScore: 455 },
  { customerNumber: 'CUST-005', customerName: 'Esther Nyambura', totalLoans: 1, activeLoans: 1, totalBorrowed: 35000, totalRepaid: 0, avgScore: 690, lastLoanDate: '2026-04-09', lastScore: 690 },
  { customerNumber: 'CUST-006', customerName: 'Felix Kamau', totalLoans: 1, activeLoans: 0, totalBorrowed: 80000, totalRepaid: 0, avgScore: 580, lastLoanDate: '2026-04-10', lastScore: 580 },
  { customerNumber: 'CUST-007', customerName: 'Grace Akinyi', totalLoans: 1, activeLoans: 1, totalBorrowed: 20000, totalRepaid: 0, avgScore: 720, lastLoanDate: '2026-04-09', lastScore: 720 },
  { customerNumber: 'CUST-008', customerName: 'Hassan Mwangi', totalLoans: 1, activeLoans: 0, totalBorrowed: 0, totalRepaid: 0, avgScore: 510, lastLoanDate: '2026-04-06', lastScore: 510 },
  { customerNumber: 'CUST-009', customerName: 'Irene Chebet', totalLoans: 1, activeLoans: 1, totalBorrowed: 45000, totalRepaid: 0, avgScore: 665, lastLoanDate: '2026-04-10', lastScore: 665 },
  { customerNumber: 'CUST-010', customerName: 'James Otieno', totalLoans: 1, activeLoans: 0, totalBorrowed: 12000, totalRepaid: 12000, avgScore: 795, lastLoanDate: '2026-03-28', lastScore: 795 },
];

export type DataSource = 'live' | 'mock';

export interface WithSource<T> {
  data: T;
  source: DataSource;
}

export async function getLoans(): Promise<WithSource<Loan[]>> {
  try {
    const res = await api.get<Loan[]>('/analytics/loans');
    return { data: res.data, source: 'live' };
  } catch {
    return { data: MOCK_LOANS, source: 'mock' };
  }
}

export async function getLoan(id: number): Promise<Loan> {
  try {
    const res = await api.get<Loan>(`/analytics/loans/${id}`);
    // If analytics projection has null fields, fall through to loan-service
    if (res.data.amount != null && res.data.score != null) {
      return res.data;
    }
  } catch {
    // analytics endpoint failed — try loan-service below
  }
  // Fallback: fetch from loan-service (source of truth, different DTO shape)
  try {
    const res = await api.get<LoanServiceResponse>(`/loans/${id}`);
    const d = res.data;
    return {
      loanId: d.id,
      customerNumber: d.customerNumber,
      customerName: '',
      amount: d.requestedAmount,
      approvedAmount: d.approvedAmount,
      score: d.score ?? 0,
      interestRate: d.interestRate ?? 0,
      totalRepaid: d.totalRepaid ?? 0,
      dueDate: d.dueDate,
      status: d.status as Loan['status'],
      createdAt: d.createdAt,
      updatedAt: d.updatedAt,
      completedAt: d.completedAt,
    };
  } catch {
    const loan = MOCK_LOANS.find((l) => l.loanId === id);
    if (loan) return loan;
    throw new Error('Loan not found');
  }
}

// loan-service returns a different DTO shape than the analytics read model
interface LoanServiceResponse {
  id: number;
  customerNumber: string;
  requestedAmount: number;
  approvedAmount: number | null;
  score: number | null;
  interestRate: number | null;
  totalRepaid: number | null;
  dueDate: string | null;
  status: string;
  createdAt: string;
  updatedAt: string;
  completedAt: string | null;
  exclusion: boolean | null;
  exclusionReason: string | null;
}

export interface CreateLoanResult {
  loan: Loan;
  exclusion: boolean;
  exclusionReason: string | null;
  amountCapped: boolean;
}

export async function createLoan(req: CreateLoanRequest): Promise<CreateLoanResult> {
  try {
    const res = await api.post<LoanServiceResponse>('/loans', req);
    const d = res.data;
    const loan: Loan = {
      loanId: d.id,
      customerNumber: d.customerNumber,
      customerName: '',
      amount: d.requestedAmount,
      approvedAmount: d.approvedAmount,
      score: d.score ?? 0,
      interestRate: d.interestRate ?? 0,
      totalRepaid: d.totalRepaid ?? 0,
      dueDate: d.dueDate,
      status: d.status as Loan['status'],
      createdAt: d.createdAt,
      updatedAt: d.updatedAt,
      completedAt: d.completedAt,
    };
    return {
      loan,
      exclusion: d.exclusion ?? false,
      exclusionReason: d.exclusionReason,
      amountCapped: d.approvedAmount != null && d.approvedAmount < d.requestedAmount,
    };
  } catch (err: unknown) {
    throw toFriendlyError(err);
  }
}

/** Normalize approval rate: backend returns 0-1 ratio, frontend expects 0-100 */
function normalizeRate(rate: number): number {
  return rate <= 1 ? rate * 100 : rate;
}

export async function getDailyStats(): Promise<WithSource<DailyStats[]>> {
  try {
    const res = await api.get<DailyStats[]>('/analytics/stats/daily');
    const data = res.data.map((d) => ({
      ...d,
      approvalRate: normalizeRate(d.approvalRate),
      avgScore: Math.round(d.avgScore),
    }));
    return { data, source: 'live' };
  } catch {
    return { data: MOCK_DAILY_STATS, source: 'mock' };
  }
}

export async function getSummary(): Promise<WithSource<LoanSummary>> {
  try {
    const res = await api.get<LoanSummary>('/analytics/stats/summary');
    const data = {
      ...res.data,
      approvalRate: normalizeRate(res.data.approvalRate),
      avgScore: Math.round(res.data.avgScore),
    };
    return { data, source: 'live' };
  } catch {
    return { data: computeSummary(MOCK_LOANS), source: 'mock' };
  }
}

export async function getCustomer(customerNumber: string): Promise<Customer360> {
  try {
    const res = await api.get<Customer360>(`/analytics/customers/${customerNumber}`);
    return res.data;
  } catch {
    const c = MOCK_CUSTOMERS.find((cu) => cu.customerNumber === customerNumber);
    if (c) return c;
    throw new Error('Customer not found');
  }
}

export async function getCustomers(): Promise<Customer360[]> {
  try {
    const res = await api.get<Customer360[]>('/analytics/customers');
    return res.data;
  } catch {
    return MOCK_CUSTOMERS;
  }
}

export async function makeRepayment(loanId: number, amount: number): Promise<RepaymentRecord> {
  try {
    const res = await api.post<RepaymentRecord>(`/loans/${loanId}/repayments`, { amount });
    return res.data;
  } catch (err: unknown) {
    throw toFriendlyError(err);
  }
}

/** Converts any axios/network error into a user-friendly Error with message */
function toFriendlyError(err: unknown): Error {
  if (axios.isAxiosError(err)) {
    const status = err.response?.status;
    const bodyMsg = err.response?.data?.message || err.response?.data?.error;
    const { title, detail } = resolveHttpError(status, bodyMsg);
    return new Error(detail ? `${title} ${detail}` : title);
  }
  if (err instanceof Error) return err;
  return new Error('An unexpected error occurred.');
}

export async function getRepayments(loanId: number): Promise<RepaymentRecord[]> {
  try {
    const res = await api.get<RepaymentRecord[]>(`/loans/${loanId}/repayments`);
    return res.data;
  } catch {
    return [];
  }
}

export async function getLoanEvents(loanId: number): Promise<LoanEvent[]> {
  try {
    const res = await api.get<LoanEvent[]>(`/analytics/loans/${loanId}/events`);
    return res.data;
  } catch {
    return [];
  }
}

export async function checkTopUpEligibility(customerNumber: string): Promise<TopUpEligibility> {
  try {
    const res = await api.get<TopUpEligibility>(`/loans/topup/eligibility`, { params: { customerNumber } });
    return res.data;
  } catch (err: unknown) {
    throw toFriendlyError(err);
  }
}

export async function createTopUpLoan(customerNumber: string, amount: number): Promise<Loan> {
  try {
    const res = await api.post<LoanServiceResponse>('/loans/topup', { customerNumber, amount });
    const d = res.data;
    return {
      loanId: d.id,
      customerNumber: d.customerNumber,
      customerName: '',
      amount: d.requestedAmount,
      approvedAmount: d.approvedAmount,
      score: d.score ?? 0,
      interestRate: d.interestRate ?? 0,
      totalRepaid: d.totalRepaid ?? 0,
      dueDate: d.dueDate,
      status: d.status as Loan['status'],
      createdAt: d.createdAt,
      updatedAt: d.updatedAt,
      completedAt: d.completedAt,
    };
  } catch (err: unknown) {
    throw toFriendlyError(err);
  }
}
