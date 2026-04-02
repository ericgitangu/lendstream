import { useState, useEffect, useCallback } from 'react';
import { FileText, CheckCircle, TrendingUp, Activity, RefreshCw, Info } from 'lucide-react';
import { getLoans, getSummary } from '../api/client';
import type { DataSource } from '../api/client';
import type { Loan, LoanSummary } from '../types/loan';
import LoanTable from '../components/LoanTable';
import LoanStatusChart from '../components/LoanStatusChart';
import InfoModal, { EndpointBadge, SectionLabel, Server, Code2, Database } from '../components/InfoModal';

interface StatCardProps {
  label: string;
  value: string | number;
  icon: React.ReactNode;
  color: string;
  sub?: string;
  onClick?: () => void;
}

function StatCard({ label, value, icon, color, sub, onClick }: StatCardProps) {
  return (
    <div
      className="card flex items-start gap-4 cursor-pointer group hover:ring-2 hover:ring-primary-500/40 transition-all duration-150"
      onClick={onClick}
    >
      <div className={`p-3 rounded-xl ${color} transition-transform group-hover:scale-110`}>{icon}</div>
      <div className="flex-1 min-w-0">
        <p className="text-xs font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider">{label}</p>
        <p className="text-2xl font-bold mt-1">{value}</p>
        {sub && <p className="text-xs text-gray-400 mt-0.5">{sub}</p>}
      </div>
      <Info size={14} className="text-gray-300 dark:text-gray-600 group-hover:text-primary-400 transition-colors mt-1 shrink-0" />
    </div>
  );
}

type ModalKey = 'total' | 'approved' | 'rate' | 'active' | null;

export default function LoanDashboard() {
  const [loans, setLoans] = useState<Loan[]>([]);
  const [summary, setSummary] = useState<LoanSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [dataSource, setDataSource] = useState<DataSource>('live');
  const [modal, setModal] = useState<ModalKey>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [loansResult, summaryResult] = await Promise.all([getLoans(), getSummary()]);
      setLoans(loansResult.data);
      setSummary(summaryResult.data);
      setDataSource(loansResult.source === 'mock' || summaryResult.source === 'mock' ? 'mock' : 'live');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const activeLoans = loans.filter(
    (l) => l.status === 'APPROVED' || l.status === 'PROCESSING' || l.status === 'SCORING'
  ).length;

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-2xl font-bold">Dashboard</h2>
          <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
            Real-time loan portfolio overview
          </p>
        </div>
        <button
          onClick={load}
          disabled={loading}
          className="btn-secondary flex items-center gap-2 text-sm"
        >
          <RefreshCw size={14} className={loading ? 'animate-spin' : ''} />
          Refresh
        </button>
      </div>

      {dataSource === 'mock' && (
        <div className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-amber-50 dark:bg-amber-900/20 border border-amber-200 dark:border-amber-800 text-amber-700 dark:text-amber-300 text-xs font-medium">
          <span className="w-2 h-2 rounded-full bg-amber-400 animate-pulse" />
          Showing mock data — backend API is unreachable
        </div>
      )}

      {/* Summary cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          label="Total Loans"
          value={summary?.totalLoans ?? loans.length}
          icon={<FileText size={20} className="text-primary-600" />}
          color="bg-primary-50 dark:bg-primary-900/30"
          sub={`KES ${(summary?.totalAmount ?? 0).toLocaleString()}`}
          onClick={() => setModal('total')}
        />
        <StatCard
          label="Approved"
          value={summary?.approvedLoans ?? 0}
          icon={<CheckCircle size={20} className="text-emerald-600" />}
          color="bg-emerald-50 dark:bg-emerald-900/30"
          sub={`+ ${summary?.completedLoans ?? 0} completed`}
          onClick={() => setModal('approved')}
        />
        <StatCard
          label="Approval Rate"
          value={`${(summary?.approvalRate ?? 0).toFixed(2)}%`}
          icon={<TrendingUp size={20} className="text-amber-600" />}
          color="bg-amber-50 dark:bg-amber-900/30"
          sub={`Avg score: ${summary?.avgScore ?? 0}`}
          onClick={() => setModal('rate')}
        />
        <StatCard
          label="Active Loans"
          value={activeLoans}
          icon={<Activity size={20} className="text-violet-600" />}
          color="bg-violet-50 dark:bg-violet-900/30"
          sub={`${summary?.rejectedLoans ?? 0} rejected`}
          onClick={() => setModal('active')}
        />
      </div>

      {/* Chart + table */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-1">
          <LoanStatusChart loans={loans} />
        </div>
        <div className="lg:col-span-2">
          <LoanTable loans={loans} />
        </div>
      </div>

      {/* === Modals === */}

      <InfoModal open={modal === 'total'} onClose={() => setModal(null)} title="Total Loans">
        <SectionLabel icon={Server} label="API Endpoint" />
        <EndpointBadge method="GET" path="/api/v1/analytics/stats/summary" />
        <p className="text-gray-500 dark:text-gray-400">
          Served by <strong>read-model-builder</strong> on port 8084 (CQRS read side).
          The API Gateway routes <code>/api/v1/analytics/**</code> to this service.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Total Loans</strong> = count of all loan records in the <code>loan_summary_view</code>
          materialized view. This view is populated by consuming <code>LOAN_CREATED</code> events
          from the <code>loan-events</code> Kafka topic.
        </p>
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Total Volume (KES)</strong> = <code>SUM(requested_amount)</code> across all loans.
        </p>

        <SectionLabel icon={Database} label="Data flow" />
        <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs leading-relaxed">
          loan-service → event_outbox → Kafka (loan-events)
          <br />→ read-model-builder → analytics_db (loan_summary_view)
          <br />→ GET /api/v1/analytics/stats/summary
        </div>
      </InfoModal>

      <InfoModal open={modal === 'approved'} onClose={() => setModal(null)} title="Approved Loans">
        <SectionLabel icon={Server} label="API Endpoint" />
        <EndpointBadge method="GET" path="/api/v1/analytics/stats/summary" />
        <p className="text-gray-500 dark:text-gray-400">
          Served by <strong>read-model-builder</strong> on port 8084.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Approved</strong> = count of loans with <code>status = 'APPROVED'</code>.
          A loan is approved when the scoring engine returns a score &ge; 300 and no exclusion flag.
        </p>
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Completed</strong> = count of loans with <code>status = 'COMPLETED'</code>
          (fully repaid loans).
        </p>

        <SectionLabel icon={Database} label="Scoring → Approval flow" />
        <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs leading-relaxed">
          loan-service → POST /api/v1/score/initiate (scoring-engine)
          <br />→ GET /api/v1/score/&#123;token&#125;
          <br />→ processScoreResult():
          <br />&nbsp;&nbsp;score &ge; 750 → 8% rate
          <br />&nbsp;&nbsp;score &ge; 650 → 12% rate
          <br />&nbsp;&nbsp;score &ge; 500 → 18% rate
          <br />&nbsp;&nbsp;score &ge; 300 → 25% rate
          <br />&nbsp;&nbsp;exclusion=true → REJECTED
          <br />→ status = APPROVED | REJECTED
        </div>
      </InfoModal>

      <InfoModal open={modal === 'rate'} onClose={() => setModal(null)} title="Approval Rate">
        <SectionLabel icon={Server} label="API Endpoint" />
        <EndpointBadge method="GET" path="/api/v1/analytics/stats/summary" />
        <p className="text-gray-500 dark:text-gray-400">
          Served by <strong>read-model-builder</strong> on port 8084.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Approval Rate</strong> = <code>(approved + completed) / totalLoans &times; 100</code>
        </p>
        <p className="text-gray-600 dark:text-gray-300">
          Both <code>APPROVED</code> and <code>COMPLETED</code> loans count as successful approvals,
          since completed loans were once approved and have been fully repaid.
        </p>
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Avg Score</strong> = mean credit score across all loans. Scores range from 300 to 850,
          calculated by the Clojure scoring engine using weighted factors: payment history (35%),
          credit utilization (30%), account age (20%), and diversity (15%).
        </p>

        <SectionLabel icon={Database} label="Also available as Prometheus metric" />
        <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs">
          loan_approval_rate &#123;application="loan-service"&#125;
        </div>
      </InfoModal>

      <InfoModal open={modal === 'active'} onClose={() => setModal(null)} title="Active Loans">
        <SectionLabel icon={Server} label="API Endpoint" />
        <EndpointBadge method="GET" path="/api/v1/analytics/loans" />
        <p className="text-gray-500 dark:text-gray-400">
          Served by <strong>read-model-builder</strong> on port 8084. Active count is computed
          client-side by filtering the full loan list.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Active Loans</strong> = count of loans where status is one of:
        </p>
        <ul className="list-disc list-inside text-gray-600 dark:text-gray-300 space-y-1 ml-2">
          <li><code>APPROVED</code> — loan approved, awaiting disbursement or repayment</li>
          <li><code>PROCESSING</code> — loan being processed</li>
          <li><code>SCORING</code> — credit scoring in progress</li>
        </ul>
        <p className="text-gray-600 dark:text-gray-300 mt-2">
          <strong>Rejected</strong> = loans with <code>status = 'REJECTED'</code>
          (score too low or exclusion flag from scoring engine).
        </p>

        <SectionLabel icon={Database} label="Also available as Prometheus metric" />
        <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs">
          active_loans_count &#123;application="loan-service"&#125;
        </div>
      </InfoModal>
    </div>
  );
}
