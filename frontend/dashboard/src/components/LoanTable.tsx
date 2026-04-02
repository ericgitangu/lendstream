import { useState, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { ChevronUp, ChevronDown, ChevronsUpDown } from 'lucide-react';
import type { Loan, LoanStatus } from '../types/loan';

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

const ALL_STATUSES: LoanStatus[] = ['APPLIED', 'SCORING', 'PROCESSING', 'APPROVED', 'REJECTED', 'FAILED', 'COMPLETED', 'CANCELLED', 'DELINQUENT'];

type SortKey = 'loanId' | 'customerName' | 'amount' | 'score' | 'interestRate' | 'status' | 'createdAt';
type SortDir = 'asc' | 'desc';

interface Props {
  loans: Loan[];
}

export default function LoanTable({ loans }: Props) {
  const navigate = useNavigate();
  const [sortKey, setSortKey] = useState<SortKey>('loanId');
  const [sortDir, setSortDir] = useState<SortDir>('desc');
  const [statusFilter, setStatusFilter] = useState<LoanStatus | ''>('');

  const toggleSort = (key: SortKey) => {
    if (sortKey === key) {
      setSortDir(sortDir === 'asc' ? 'desc' : 'asc');
    } else {
      setSortKey(key);
      setSortDir('desc');
    }
  };

  const filtered = useMemo(() => {
    let result = [...loans];
    if (statusFilter) {
      result = result.filter((l) => l.status === statusFilter);
    }
    result.sort((a, b) => {
      const aVal = a[sortKey];
      const bVal = b[sortKey];
      if (typeof aVal === 'number' && typeof bVal === 'number') {
        return sortDir === 'asc' ? aVal - bVal : bVal - aVal;
      }
      const aStr = String(aVal);
      const bStr = String(bVal);
      return sortDir === 'asc' ? aStr.localeCompare(bStr) : bStr.localeCompare(aStr);
    });
    return result;
  }, [loans, sortKey, sortDir, statusFilter]);

  const SortIcon = ({ col }: { col: SortKey }) => {
    if (sortKey !== col) return <ChevronsUpDown size={14} className="text-gray-400" />;
    return sortDir === 'asc' ? <ChevronUp size={14} /> : <ChevronDown size={14} />;
  };

  const columns: { key: SortKey; label: string }[] = [
    { key: 'loanId', label: 'ID' },
    { key: 'customerName', label: 'Customer' },
    { key: 'amount', label: 'Amount (KES)' },
    { key: 'score', label: 'Score' },
    { key: 'interestRate', label: 'Rate %' },
    { key: 'status', label: 'Status' },
    { key: 'createdAt', label: 'Date' },
  ];

  const RepaymentBar = ({ loan }: { loan: Loan }) => {
    if (!['APPROVED', 'DELINQUENT', 'COMPLETED'].includes(loan.status) || loan.approvedAmount == null) {
      return null;
    }
    // COMPLETED loans are fully repaid by definition, even if total_repaid wasn't tracked
    const pct = loan.status === 'COMPLETED' ? 100 : Math.min(100, ((loan.totalRepaid ?? 0) / loan.approvedAmount) * 100);
    const isPastDue = loan.dueDate ? new Date(loan.dueDate) < new Date() : false;
    return (
      <div className="w-20">
        <div className="w-full h-1.5 bg-gray-200 dark:bg-gray-700 rounded-full overflow-hidden">
          <div
            className={`h-full rounded-full ${pct >= 100 ? 'bg-emerald-500' : isPastDue ? 'bg-orange-500' : 'bg-primary-500'}`}
            style={{ width: `${pct}%` }}
          />
        </div>
        <span className="text-[10px] text-gray-400 mt-0.5 block">{pct.toFixed(0)}%</span>
      </div>
    );
  };

  return (
    <div className="card overflow-hidden !p-0">
      {/* Filter bar */}
      <div className="flex items-center justify-between px-4 py-3 border-b border-gray-200 dark:border-gray-700">
        <h3 className="font-semibold text-sm">Loan Applications</h3>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as LoanStatus | '')}
          className="input-field w-auto text-sm py-1.5"
        >
          <option value="">All Statuses</option>
          {ALL_STATUSES.map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </select>
      </div>

      {/* Table */}
      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800/50">
              {columns.map(({ key, label }) => (
                <th
                  key={key}
                  onClick={() => toggleSort(key)}
                  className="px-4 py-3 text-left font-medium text-gray-500 dark:text-gray-400 cursor-pointer select-none hover:text-gray-700 dark:hover:text-gray-200 whitespace-nowrap"
                >
                  <span className="inline-flex items-center gap-1">
                    {label}
                    <SortIcon col={key} />
                  </span>
                </th>
              ))}
              <th className="px-4 py-3 text-left font-medium text-gray-500 dark:text-gray-400 whitespace-nowrap">Repaid</th>
            </tr>
          </thead>
          <tbody>
            {filtered.map((loan) => (
              <tr
                key={loan.loanId}
                onClick={() => navigate(`/loans/${loan.loanId}`)}
                className="border-b border-gray-100 dark:border-gray-800 hover:bg-gray-50 dark:hover:bg-gray-800/40 cursor-pointer transition-colors"
              >
                <td className="px-4 py-3 font-mono text-xs text-gray-500 dark:text-gray-400">#{loan.loanId}</td>
                <td className="px-4 py-3">
                  <div className="font-medium">{loan.customerName}</div>
                  <div className="text-xs text-gray-500 dark:text-gray-400">{loan.customerNumber}</div>
                </td>
                <td className="px-4 py-3 font-mono">
                  {loan.approvedAmount != null && loan.approvedAmount !== loan.amount ? (
                    <div>
                      <span>{loan.approvedAmount.toLocaleString()}</span>
                      <div className="text-[10px] text-gray-400 line-through">{loan.amount?.toLocaleString()}</div>
                    </div>
                  ) : (
                    loan.amount?.toLocaleString() ?? '—'
                  )}
                </td>
                <td className="px-4 py-3 font-mono">
                  {loan.score != null ? loan.score : (
                    loan.status === 'FAILED'
                      ? <span className="text-xs text-red-400">Failed</span>
                      : <span className="text-xs text-gray-400">Pending</span>
                  )}
                </td>
                <td className="px-4 py-3 font-mono">
                  {loan.interestRate != null ? `${loan.interestRate}%` : (
                    loan.status === 'REJECTED'
                      ? <span className="text-xs text-red-400">Rejected</span>
                      : loan.status === 'FAILED'
                      ? <span className="text-xs text-red-400">Failed</span>
                      : <span className="text-xs text-gray-400">Pending</span>
                  )}
                </td>
                <td className="px-4 py-3">
                  <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${STATUS_COLORS[loan.status]}`}>
                    {loan.status}
                  </span>
                </td>
                <td className="px-4 py-3 text-gray-500 dark:text-gray-400 whitespace-nowrap">
                  {new Date(loan.createdAt).toLocaleDateString()}
                </td>
                <td className="px-4 py-3">
                  <RepaymentBar loan={loan} />
                </td>
              </tr>
            ))}
            {filtered.length === 0 && (
              <tr>
                <td colSpan={8} className="px-4 py-12 text-center text-gray-400">
                  No loans found.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
