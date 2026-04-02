import { useState, useEffect, useCallback } from 'react';
import { useParams, useLocation, Link } from 'react-router-dom';
import { ArrowLeft, Clock, User, CreditCard, Percent, CalendarDays, CheckCircle, AlertTriangle, Banknote, TrendingUp } from 'lucide-react';
import { getLoan, makeRepayment, getRepayments, getLoanEvents, checkTopUpEligibility, createTopUpLoan } from '../api/client';
import type { Loan, LoanStatus, LoanEvent, RepaymentRecord, TimelineEntry, TopUpEligibility } from '../types/loan';
import CreditScoreGauge from '../components/CreditScoreGauge';
import { useToast } from '../components/Toast';
import { SUCCESS, ERR } from '../lib/messages';
import { repaymentSchema } from '../lib/validation';
import ValidatedInput from '../components/ValidatedInput';

const STATUS_COLORS: Record<LoanStatus, string> = {
  APPROVED: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-400',
  REJECTED: 'bg-red-100 text-red-700 dark:bg-red-900/40 dark:text-red-400',
  PROCESSING: 'bg-yellow-100 text-yellow-700 dark:bg-yellow-900/40 dark:text-yellow-400',
  SCORING: 'bg-yellow-100 text-yellow-700 dark:bg-yellow-900/40 dark:text-yellow-400',
  COMPLETED: 'bg-blue-100 text-blue-700 dark:bg-blue-900/40 dark:text-blue-400',
  APPLIED: 'bg-gray-100 text-gray-700 dark:bg-gray-700 dark:text-gray-300',
  FAILED: 'bg-red-100 text-red-700 dark:bg-red-900/40 dark:text-red-400',
  CANCELLED: 'bg-gray-100 text-gray-500 dark:bg-gray-700 dark:text-gray-400',
  DELINQUENT: 'bg-orange-100 text-orange-700 dark:bg-orange-900/40 dark:text-orange-400',
};

const EVENT_LABELS: Record<string, string> = {
  LOAN_CREATED: 'Application Submitted',
  LOAN_SCORING: 'Credit Scoring Started',
  LOAN_SCORED: 'Score Received',
  LOAN_APPROVED: 'Loan Approved',
  LOAN_REJECTED: 'Loan Rejected',
  LOAN_COMPLETED: 'Loan Completed',
  LOAN_FAILED: 'Processing Failed',
  LOAN_CANCELLED: 'Loan Cancelled',
  LOAN_REPAYMENT: 'Repayment Received',
  LOAN_TOPUP_CREATED: 'Top-Up Approved',
};

function eventsToTimeline(events: LoanEvent[]): TimelineEntry[] {
  return events.map((e) => ({
    timestamp: e.createdAt,
    event: EVENT_LABELS[e.eventType] || e.eventType,
    detail: e.detail || '',
  }));
}

function InfoRow({ icon, label, value }: { icon: React.ReactNode; label: string; value: string }) {
  return (
    <div className="flex items-center gap-3 py-3 border-b border-gray-100 dark:border-gray-700 last:border-0">
      <div className="text-gray-400">{icon}</div>
      <div className="flex-1">
        <p className="text-xs text-gray-500 dark:text-gray-400">{label}</p>
        <p className="font-medium text-sm">{value}</p>
      </div>
    </div>
  );
}

export default function LoanDetail() {
  const { id } = useParams<{ id: string }>();
  const location = useLocation();
  const passedLoan = (location.state as { loan?: Loan } | null)?.loan;
  const [loan, setLoan] = useState<Loan | null>(passedLoan ?? null);
  const [loading, setLoading] = useState(!passedLoan);
  const [error, setError] = useState('');
  const [repayments, setRepayments] = useState<RepaymentRecord[]>([]);
  const [loanEvents, setLoanEvents] = useState<LoanEvent[]>([]);
  const [repayAmount, setRepayAmount] = useState('');
  const [repaying, setRepaying] = useState(false);
  const [topUpEligibility, setTopUpEligibility] = useState<TopUpEligibility | null>(null);
  const [topUpAmount, setTopUpAmount] = useState('');
  const [topUpLoading, setTopUpLoading] = useState(false);
  const [topUpSubmitting, setTopUpSubmitting] = useState(false);
  const { toast } = useToast();

  useEffect(() => {
    if (!id || passedLoan) return;
    setLoading(true);
    getLoan(Number(id))
      .then(setLoan)
      .catch((e: Error) => setError(e.message))
      .finally(() => setLoading(false));
  }, [id, passedLoan]);

  useEffect(() => {
    if (!id) return;
    getRepayments(Number(id)).then(setRepayments);
    getLoanEvents(Number(id)).then(setLoanEvents);
  }, [id]);

  const isRepayable = loan?.status === 'APPROVED' || loan?.status === 'DELINQUENT';
  const outstanding = loan?.approvedAmount != null ? loan.approvedAmount - (loan.totalRepaid ?? 0) : 0;
  const repayPct = loan?.approvedAmount ? Math.min(100, ((loan.totalRepaid ?? 0) / loan.approvedAmount) * 100) : 0;
  const isPastDue = loan?.dueDate ? new Date(loan.dueDate) < new Date() : false;

  const validateRepayAmount = useCallback((raw: string): string | null => {
    if (!raw) return null;
    const num = Number(raw);
    const schema = repaymentSchema(outstanding);
    const result = schema.shape.amount.safeParse(num);
    if (result.success) return null;
    return result.error.issues[0]?.message ?? 'Invalid amount.';
  }, [outstanding]);

  const handleRepay = async () => {
    if (!loan || !id) return;
    const amt = Number(repayAmount);
    const schema = repaymentSchema(outstanding);
    const parsed = schema.safeParse({ amount: amt || undefined });
    if (!parsed.success) {
      toast('error', parsed.error.issues[0].message);
      return;
    }
    setRepaying(true);
    try {
      const result = await makeRepayment(Number(id), amt);
      if (result.fullyRepaid) {
        const s = SUCCESS.LOAN_FULLY_REPAID(amt);
        toast('success', s.title, s.detail);
      } else {
        const s = SUCCESS.PAYMENT_RECORDED(amt, result.remainingBalance);
        toast('success', s.title, s.detail);
      }
      setRepayAmount('');
      setLoan((prev) => prev ? { ...prev, totalRepaid: result.totalRepaid, status: result.fullyRepaid ? 'COMPLETED' : prev.status } : prev);
      setRepayments((prev) => [result, ...prev]);
      getLoanEvents(Number(id)).then(setLoanEvents);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : ERR.PAYMENT_FAILED.detail;
      toast('error', ERR.PAYMENT_FAILED.title, msg);
    } finally {
      setRepaying(false);
    }
  };

  const handleCheckTopUp = async () => {
    if (!loan) return;
    setTopUpLoading(true);
    try {
      const elig = await checkTopUpEligibility(loan.customerNumber);
      setTopUpEligibility(elig);
      if (!elig.eligible) {
        toast('warning', 'Not eligible for top-up', elig.reason || 'Requirements not met.');
      }
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Could not check eligibility.';
      toast('error', 'Top-up check failed', msg);
    } finally {
      setTopUpLoading(false);
    }
  };

  const handleTopUpSubmit = async () => {
    if (!loan || !topUpEligibility?.eligible) return;
    const amt = Number(topUpAmount);
    if (!amt || amt <= 0 || amt > (topUpEligibility.maxTopUpAmount ?? 0)) {
      toast('error', 'Invalid amount', `Enter between KES 1 and KES ${topUpEligibility.maxTopUpAmount?.toLocaleString()}.`);
      return;
    }
    setTopUpSubmitting(true);
    try {
      const newLoan = await createTopUpLoan(loan.customerNumber, amt);
      toast('success', `Top-up of KES ${(newLoan.approvedAmount ?? amt).toLocaleString()} added to loan`, 'Balance updated.');
      setTopUpAmount('');
      setTopUpEligibility(null);
      // Refresh parent loan data to show updated balance
      const refreshed = await getLoan(Number(id));
      setLoan(refreshed);
      getLoanEvents(Number(id)).then(setLoanEvents);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Top-up failed.';
      toast('error', 'Top-up failed', msg);
    } finally {
      setTopUpSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="w-8 h-8 border-3 border-primary-500/30 border-t-primary-500 rounded-full animate-spin" />
      </div>
    );
  }

  if (error || !loan) {
    return (
      <div className="text-center py-16">
        <p className="text-red-500 mb-4">{error || 'Loan not found'}</p>
        <Link to="/" className="btn-secondary inline-flex items-center gap-2">
          <ArrowLeft size={16} /> Back to Dashboard
        </Link>
      </div>
    );
  }

  const timeline = eventsToTimeline(loanEvents);

  return (
    <div className="space-y-6 max-w-4xl mx-auto">
      {/* Back link */}
      <Link
        to="/"
        className="inline-flex items-center gap-1.5 text-sm text-gray-500 hover:text-gray-700 dark:text-gray-400 dark:hover:text-gray-200"
      >
        <ArrowLeft size={16} /> Back to Dashboard
      </Link>

      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-2xl font-bold">Loan #{loan.loanId}</h2>
          <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">{loan.customerName}</p>
        </div>
        <span className={`inline-flex items-center px-3 py-1.5 rounded-full text-sm font-medium ${STATUS_COLORS[loan.status]}`}>
          {loan.status}
        </span>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Loan info */}
        <div className="lg:col-span-2 card">
          <h3 className="font-semibold text-sm mb-3">Loan Information</h3>
          <InfoRow icon={<User size={16} />} label="Customer" value={`${loan.customerName ?? 'Unknown'} (${loan.customerNumber})`} />
          <InfoRow icon={<CreditCard size={16} />} label="Requested" value={`KES ${loan.amount?.toLocaleString() ?? '—'}`} />
          {loan.approvedAmount != null && (
            <InfoRow icon={<CreditCard size={16} />} label="Approved Amount" value={`KES ${loan.approvedAmount.toLocaleString()}`} />
          )}
          <InfoRow icon={<Percent size={16} />} label="Interest Rate" value={loan.interestRate != null ? `${loan.interestRate}%` : '—'} />
          <InfoRow icon={<CalendarDays size={16} />} label="Applied" value={new Date(loan.createdAt).toLocaleString()} />
          {loan.dueDate && (
            <InfoRow
              icon={isPastDue ? <AlertTriangle size={16} className="text-orange-500" /> : <CalendarDays size={16} />}
              label="Due Date"
              value={`${new Date(loan.dueDate).toLocaleDateString()}${isPastDue && loan.status !== 'COMPLETED' ? ' (OVERDUE)' : ''}`}
            />
          )}
          <InfoRow icon={<Clock size={16} />} label="Last Updated" value={new Date(loan.updatedAt).toLocaleString()} />
          {loan.completedAt && (
            <InfoRow icon={<CheckCircle size={16} />} label="Completed" value={new Date(loan.completedAt).toLocaleString()} />
          )}
        </div>

        {/* Credit score */}
        <div className="card flex flex-col items-center justify-center">
          <CreditScoreGauge score={loan.score} />
        </div>
      </div>

      {/* Repayment Section */}
      {loan.approvedAmount != null && (loan.status === 'APPROVED' || loan.status === 'DELINQUENT' || loan.status === 'COMPLETED') && (
        <div className="card">
          <h3 className="font-semibold text-sm mb-4">Repayment</h3>

          {/* Progress bar */}
          <div className="mb-4">
            <div className="flex justify-between text-xs text-gray-500 dark:text-gray-400 mb-1">
              <span>KES {(loan.totalRepaid ?? 0).toLocaleString()} repaid</span>
              <span>KES {loan.approvedAmount.toLocaleString()} total</span>
            </div>
            <div className="w-full h-3 bg-gray-200 dark:bg-gray-700 rounded-full overflow-hidden">
              <div
                className={`h-full rounded-full transition-all ${repayPct >= 100 ? 'bg-emerald-500' : isPastDue ? 'bg-orange-500' : 'bg-primary-500'}`}
                style={{ width: `${repayPct}%` }}
              />
            </div>
            <div className="flex justify-between text-xs mt-1">
              <span className="text-gray-400">{repayPct.toFixed(0)}% repaid</span>
              {outstanding > 0 && <span className="font-medium">KES {outstanding.toLocaleString()} remaining</span>}
            </div>
          </div>

          {/* Repayment form */}
          {isRepayable && (
            <div className="flex items-end gap-3 mb-4">
              <ValidatedInput
                label="Payment Amount (KES)"
                value={repayAmount}
                onChange={setRepayAmount}
                validate={validateRepayAmount}
                type="number"
                placeholder={`Max: ${outstanding.toLocaleString()}`}
                className="flex-1"
              />
              <button
                onClick={handleRepay}
                disabled={repaying || !repayAmount}
                className="btn-primary flex items-center gap-2 h-[42px]"
              >
                {repaying ? (
                  <div className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                ) : (
                  <Banknote size={16} />
                )}
                Pay
              </button>
            </div>
          )}

          {/* Repayment history */}
          {repayments.length > 0 && (
            <div>
              <h4 className="text-xs font-medium text-gray-500 dark:text-gray-400 mb-2">Payment History</h4>
              <div className="space-y-2">
                {repayments.map((r) => (
                  <div key={r.id} className="flex items-center justify-between text-sm py-2 border-b border-gray-100 dark:border-gray-700 last:border-0">
                    <div>
                      <span className="font-mono font-medium">KES {r.amount.toLocaleString()}</span>
                      {r.late && <span className="ml-2 text-xs text-orange-500 font-medium">LATE</span>}
                    </div>
                    <span className="text-xs text-gray-400">{new Date(r.paidAt).toLocaleString()}</span>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Top-Up Section */}
          {isRepayable && repayments.length > 0 && (
            <div className="mt-4 pt-4 border-t border-gray-100 dark:border-gray-700">
              {!topUpEligibility ? (
                <button
                  onClick={handleCheckTopUp}
                  disabled={topUpLoading}
                  className="btn-secondary flex items-center gap-2 text-sm"
                >
                  {topUpLoading ? (
                    <div className="w-4 h-4 border-2 border-gray-400/30 border-t-gray-400 rounded-full animate-spin" />
                  ) : (
                    <TrendingUp size={16} />
                  )}
                  Check Top-Up Eligibility
                </button>
              ) : topUpEligibility.eligible ? (
                <div className="space-y-3">
                  <div className="flex items-center gap-2 text-sm text-emerald-600 dark:text-emerald-400">
                    <CheckCircle size={16} />
                    <span className="font-medium">Eligible for top-up up to KES {topUpEligibility.maxTopUpAmount?.toLocaleString()}</span>
                  </div>
                  <p className="text-xs text-gray-500 dark:text-gray-400">
                    Based on KES {topUpEligibility.repaidAmount?.toLocaleString()} repaid ({topUpEligibility.repaymentPercentage.toFixed(0)}% of loan).
                  </p>
                  <div className="flex items-end gap-3">
                    <ValidatedInput
                      label="Top-Up Amount (KES)"
                      value={topUpAmount}
                      onChange={setTopUpAmount}
                      validate={(raw) => {
                        if (!raw) return null;
                        const num = Number(raw);
                        if (isNaN(num) || num <= 0) return 'Enter a positive amount.';
                        if (num > (topUpEligibility.maxTopUpAmount ?? 0)) return `Max KES ${topUpEligibility.maxTopUpAmount?.toLocaleString()}.`;
                        return null;
                      }}
                      type="number"
                      placeholder={`Max: ${topUpEligibility.maxTopUpAmount?.toLocaleString()}`}
                      className="flex-1"
                    />
                    <button
                      onClick={handleTopUpSubmit}
                      disabled={topUpSubmitting || !topUpAmount}
                      className="btn-primary flex items-center gap-2 h-[42px]"
                    >
                      {topUpSubmitting ? (
                        <div className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                      ) : (
                        <TrendingUp size={16} />
                      )}
                      Apply
                    </button>
                  </div>
                </div>
              ) : (
                <div className="flex items-center gap-2 text-sm text-gray-500 dark:text-gray-400">
                  <AlertTriangle size={16} className="text-amber-500" />
                  <span>{topUpEligibility.reason || 'Not eligible for top-up at this time.'}</span>
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* Timeline */}
      <div className="card">
        <h3 className="font-semibold text-sm mb-4">Event Timeline</h3>
        {timeline.length === 0 ? (
          <p className="text-sm text-gray-400 py-4">No events recorded yet.</p>
        ) : (
        <div className="relative pl-6">
          <div className="absolute left-[9px] top-2 bottom-2 w-0.5 bg-gray-200 dark:bg-gray-700" />
          {timeline.map((evt, i) => {
            const isRepayEvt = evt.event.includes('Payment') || evt.event.includes('Repayment');
            const isComplete = evt.event === 'Loan Completed';
            const isReject = evt.event.includes('Rejected') || evt.event.includes('Failed');
            const isTopUp = evt.event.includes('Top-Up');
            const dotColor = isComplete ? 'border-emerald-500 bg-emerald-500'
              : isTopUp ? 'border-purple-500 bg-purple-500'
              : isRepayEvt ? 'border-emerald-500 bg-white dark:bg-gray-800'
              : isReject ? 'border-red-500 bg-white dark:bg-gray-800'
              : 'border-primary-500 bg-white dark:bg-gray-800';
            return (
              <div key={i} className="relative pb-6 last:pb-0">
                <div className={`absolute left-[-15px] top-1.5 w-3 h-3 rounded-full border-2 ${dotColor}`} />
                <div className="ml-4">
                  <p className={`text-sm font-medium ${isTopUp ? 'text-purple-600 dark:text-purple-400' : isRepayEvt ? 'text-emerald-600 dark:text-emerald-400' : ''}`}>{evt.event}</p>
                  <p className="text-xs text-gray-500 dark:text-gray-400 mt-0.5">{evt.detail}</p>
                  <p className="text-xs text-gray-400 mt-1">{new Date(evt.timestamp).toLocaleString()}</p>
                </div>
              </div>
            );
          })}
        </div>
        )}
      </div>
    </div>
  );
}
