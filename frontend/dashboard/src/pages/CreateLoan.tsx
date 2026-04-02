import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { Send, CheckCircle2, AlertTriangle, XCircle, ArrowRight, AlertCircle } from 'lucide-react';
import { createLoan, getCustomers } from '../api/client';
import type { Customer360, Loan } from '../types/loan';
import { useToast } from '../components/Toast';
import { SUCCESS, WARN, ERR } from '../lib/messages';
import { createLoanSchema } from '../lib/validation';
import ValidatedInput from '../components/ValidatedInput';

export default function CreateLoan() {
  const [customers, setCustomers] = useState<Customer360[]>([]);
  const [loadingCustomers, setLoadingCustomers] = useState(true);
  const [customerNumber, setCustomerNumber] = useState('');
  const [customerTouched, setCustomerTouched] = useState(false);
  const [amount, setAmount] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState<{ severity: 'success' | 'warning' | 'error'; message: string; detail?: string; loan?: Loan } | null>(null);
  const { toast } = useToast();

  useEffect(() => {
    getCustomers()
      .then(setCustomers)
      .finally(() => setLoadingCustomers(false));
  }, []);

  const validateAmount = useCallback((raw: string): string | null => {
    if (!raw) return null; // Don't show error for empty (will catch on submit)
    const num = Number(raw);
    const result = createLoanSchema.shape.amount.safeParse(num);
    if (result.success) return null;
    return result.error.issues[0]?.message ?? 'Invalid amount.';
  }, []);

  const customerError = customerTouched && !customerNumber ? 'Please select a customer.' : null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setResult(null);
    setCustomerTouched(true);

    // Full Zod validation
    const parsed = createLoanSchema.safeParse({
      customerNumber,
      amount: amount ? Number(amount) : undefined,
    });

    if (!parsed.success) {
      const firstError = parsed.error.issues[0];
      toast('error', firstError.message);
      return;
    }

    setSubmitting(true);
    try {
      const { loan, exclusion, exclusionReason, amountCapped } = await createLoan({
        customerNumber: parsed.data.customerNumber,
        amount: parsed.data.amount,
      });
      const customer = customers.find((c) => c.customerNumber === customerNumber);
      if (customer) loan.customerName = customer.customerName;

      if (loan.status === 'REJECTED') {
        const detail = exclusion
          ? `Reason: ${exclusionReason || 'Credit score too low'} (Score: ${loan.score})`
          : `Credit score ${loan.score} is below the minimum threshold.`;
        toast('error', `Loan #${loan.loanId} was rejected`, detail);
        setResult({ severity: 'error', message: `Loan #${loan.loanId} was rejected.`, detail, loan });
      } else if (amountCapped) {
        const w = WARN.LOAN_AMOUNT_CAPPED(loan.loanId, loan.amount, loan.approvedAmount!);
        toast('warning', w.title, w.detail);
        setResult({
          severity: 'warning',
          message: w.title,
          detail: `Score: ${loan.score} — Rate: ${loan.interestRate}%.`,
          loan,
        });
      } else {
        const s = SUCCESS.LOAN_APPROVED(loan.loanId, loan.approvedAmount ?? loan.amount, loan.interestRate);
        toast('success', s.title, s.detail);
        setResult({ severity: 'success', message: s.title, detail: s.detail, loan });
      }
      setCustomerNumber('');
      setAmount('');
      setCustomerTouched(false);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : ERR.LOAN_CREATE_FAILED.detail;
      toast('error', ERR.LOAN_CREATE_FAILED.title, msg);
      setResult({ severity: 'error', message: msg });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-lg mx-auto">
      <h2 className="text-2xl font-bold mb-1">New Loan Application</h2>
      <p className="text-sm text-gray-500 dark:text-gray-400 mb-8">
        Submit a loan request for credit scoring and processing.
      </p>

      <form onSubmit={handleSubmit} noValidate className="card space-y-6">
        {/* Customer */}
        <div>
          <label className="block text-sm font-medium mb-1.5">Customer</label>
          <div className="relative">
            <select
              value={customerNumber}
              onChange={(e) => { setCustomerNumber(e.target.value); setCustomerTouched(true); }}
              onBlur={() => setCustomerTouched(true)}
              className={`input-field pr-10 ${customerError ? 'border-red-400 dark:border-red-500 focus:ring-red-400/40 focus:border-red-400' : ''}`}
            >
              <option value="">
                {loadingCustomers
                  ? 'Loading customers...'
                  : customers.length
                  ? 'Select an eligible customer...'
                  : 'No eligible customers'}
              </option>
              {customers.map((c) => (
                <option key={c.customerNumber} value={c.customerNumber}>
                  {c.customerName} ({c.customerNumber}){c.lastScore ? ` -- Score: ${c.lastScore}` : ''}
                </option>
              ))}
            </select>
            {customerError && (
              <div className="absolute right-8 top-1/2 -translate-y-1/2 text-red-400">
                <AlertCircle size={16} />
              </div>
            )}
          </div>
          {customerError && (
            <p className="text-xs text-red-500 dark:text-red-400 mt-1 animate-fade-in">{customerError}</p>
          )}
        </div>

        {/* Amount */}
        <ValidatedInput
          label="Loan Amount (KES)"
          value={amount}
          onChange={setAmount}
          validate={validateAmount}
          type="number"
          placeholder="e.g. 25000"
          hint="Min: 100 — Max: 50,000"
        />

        {/* Submit */}
        <button
          type="submit"
          disabled={submitting}
          className="btn-primary w-full flex items-center justify-center gap-2"
        >
          {submitting ? (
            <>
              <div className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
              Submitting...
            </>
          ) : (
            <>
              <Send size={16} />
              Submit Loan Application
            </>
          )}
        </button>

        {/* Result */}
        {result && (
          <div
            className={`flex items-start gap-3 p-4 rounded-lg text-sm ${
              result.severity === 'success'
                ? 'bg-emerald-50 text-emerald-800 dark:bg-emerald-900/30 dark:text-emerald-300'
                : result.severity === 'warning'
                ? 'bg-amber-50 text-amber-800 dark:bg-amber-900/30 dark:text-amber-300'
                : 'bg-red-50 text-red-800 dark:bg-red-900/30 dark:text-red-300'
            }`}
          >
            {result.severity === 'success' ? (
              <CheckCircle2 size={18} className="mt-0.5 shrink-0" />
            ) : result.severity === 'warning' ? (
              <AlertTriangle size={18} className="mt-0.5 shrink-0" />
            ) : (
              <XCircle size={18} className="mt-0.5 shrink-0" />
            )}
            <div>
              <p className="font-medium">{result.message}</p>
              {result.detail && <p className="mt-1 opacity-80">{result.detail}</p>}
              {result.loan && (
                <Link
                  to={`/loans/${result.loan.loanId}`}
                  state={{ loan: result.loan }}
                  className="inline-flex items-center gap-1 mt-2 text-sm font-medium underline"
                >
                  View Loan <ArrowRight size={14} />
                </Link>
              )}
            </div>
          </div>
        )}
      </form>
    </div>
  );
}
