import { useState, useEffect } from 'react';
import { Info, RefreshCw } from 'lucide-react';
import { getDailyStats, getSummary } from '../api/client';
import type { DataSource } from '../api/client';
import type { DailyStats, LoanSummary } from '../types/loan';
import LoanVolumeChart from '../components/LoanVolumeChart';
import ApprovalRateCard from '../components/ApprovalRateCard';
import ScoringLatencyChart from '../components/ScoringLatencyChart';
import InfoModal, { EndpointBadge, SectionLabel, Server, Code2, Database } from '../components/InfoModal';

type ModalKey = 'volume' | 'approval' | 'latency' | 'daily' | null;

export default function Analytics() {
  const [stats, setStats] = useState<DailyStats[]>([]);
  const [summary, setSummary] = useState<LoanSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [dataSource, setDataSource] = useState<DataSource>('live');
  const [modal, setModal] = useState<ModalKey>(null);
  const [selectedRow, setSelectedRow] = useState<DailyStats | null>(null);

  const load = async () => {
    setLoading(true);
    try {
      const [statsResult, summaryResult] = await Promise.all([getDailyStats(), getSummary()]);
      setStats(statsResult.data);
      setSummary(summaryResult.data);
      setDataSource(statsResult.source === 'mock' || summaryResult.source === 'mock' ? 'mock' : 'live');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="w-8 h-8 border-3 border-primary-500/30 border-t-primary-500 rounded-full animate-spin" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-2xl font-bold">Analytics</h2>
          <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
            Loan portfolio performance and scoring metrics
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

      {/* Summary chips */}
      {summary && (
        <div className="flex flex-wrap gap-3">
          {[
            { label: 'Total', value: summary.totalLoans, color: 'bg-primary-100 text-primary-700 dark:bg-primary-900/40 dark:text-primary-300' },
            { label: 'Approved', value: summary.approvedLoans, color: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300' },
            { label: 'Rejected', value: summary.rejectedLoans, color: 'bg-red-100 text-red-700 dark:bg-red-900/40 dark:text-red-300' },
            { label: 'Processing', value: summary.processingLoans, color: 'bg-amber-100 text-amber-700 dark:bg-amber-900/40 dark:text-amber-300' },
            { label: 'Completed', value: summary.completedLoans, color: 'bg-blue-100 text-blue-700 dark:bg-blue-900/40 dark:text-blue-300' },
            { label: 'Avg Score', value: summary.avgScore, color: 'bg-violet-100 text-violet-700 dark:bg-violet-900/40 dark:text-violet-300' },
          ].map((chip) => (
            <span key={chip.label} className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-semibold ${chip.color}`}>
              {chip.label}: {chip.value}
            </span>
          ))}
        </div>
      )}

      {/* Top row */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 relative group cursor-pointer" onClick={() => setModal('volume')}>
          <LoanVolumeChart stats={stats} />
          <div className="absolute top-4 right-4 opacity-0 group-hover:opacity-100 transition-opacity">
            <Info size={16} className="text-gray-400" />
          </div>
        </div>
        <div className="relative group cursor-pointer" onClick={() => setModal('approval')}>
          <ApprovalRateCard stats={stats} />
          <div className="absolute top-4 right-4 opacity-0 group-hover:opacity-100 transition-opacity">
            <Info size={16} className="text-gray-400" />
          </div>
        </div>
      </div>

      {/* Latency chart */}
      <div className="relative group cursor-pointer" onClick={() => setModal('latency')}>
        <ScoringLatencyChart />
        <div className="absolute top-4 right-4 opacity-0 group-hover:opacity-100 transition-opacity">
          <Info size={16} className="text-gray-400" />
        </div>
      </div>

      {/* Daily stats table */}
      <div className="card overflow-hidden !p-0">
        <div className="px-4 py-3 border-b border-gray-200 dark:border-gray-700 flex items-center justify-between">
          <h3 className="font-semibold text-sm">Daily Statistics</h3>
          <button
            onClick={() => setModal('daily')}
            className="p-1 rounded text-gray-400 hover:text-primary-500 transition-colors"
          >
            <Info size={14} />
          </button>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800/50">
                <th className="px-4 py-3 text-left font-medium text-gray-500 dark:text-gray-400">Date</th>
                <th className="px-4 py-3 text-right font-medium text-gray-500 dark:text-gray-400">Total</th>
                <th className="px-4 py-3 text-right font-medium text-gray-500 dark:text-gray-400">Approved</th>
                <th className="px-4 py-3 text-right font-medium text-gray-500 dark:text-gray-400">Rejected</th>
                <th className="px-4 py-3 text-right font-medium text-gray-500 dark:text-gray-400">Volume (KES)</th>
                <th className="px-4 py-3 text-right font-medium text-gray-500 dark:text-gray-400">Avg Score</th>
                <th className="px-4 py-3 text-right font-medium text-gray-500 dark:text-gray-400">Approval %</th>
              </tr>
            </thead>
            <tbody>
              {stats.map((s) => (
                <tr
                  key={s.statDate}
                  onClick={() => setSelectedRow(s)}
                  className="border-b border-gray-100 dark:border-gray-800 hover:bg-primary-50 dark:hover:bg-primary-900/10 cursor-pointer transition-colors group"
                >
                  <td className="px-4 py-3 font-medium">
                    <span className="flex items-center gap-2">
                      {s.statDate}
                      <Info size={12} className="text-gray-300 dark:text-gray-600 group-hover:text-primary-400 transition-colors" />
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right font-mono">{s.totalLoans}</td>
                  <td className="px-4 py-3 text-right font-mono text-emerald-600 dark:text-emerald-400">{s.approvedLoans}</td>
                  <td className="px-4 py-3 text-right font-mono text-red-600 dark:text-red-400">{s.rejectedLoans}</td>
                  <td className="px-4 py-3 text-right font-mono">{s.totalAmount.toLocaleString()}</td>
                  <td className="px-4 py-3 text-right font-mono">{s.avgScore}</td>
                  <td className="px-4 py-3 text-right">
                    <span className={`font-mono ${s.approvalRate >= 60 ? 'text-emerald-600 dark:text-emerald-400' : 'text-amber-600 dark:text-amber-400'}`}>
                      {s.approvalRate.toFixed(2)}%
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* === Modals === */}

      <InfoModal open={modal === 'volume'} onClose={() => setModal(null)} title="Daily Loan Volume">
        <SectionLabel icon={Server} label="API Endpoint" />
        <EndpointBadge method="GET" path="/api/v1/analytics/stats/daily" />
        <p className="text-gray-500 dark:text-gray-400">
          Served by <strong>read-model-builder</strong> on port 8084.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          The <code>DailyStatsProjection</code> Kafka consumer aggregates loan events by day.
          Each <code>LOAN_CREATED</code>, <code>LOAN_APPROVED</code>, or <code>LOAN_REJECTED</code>
          event increments the corresponding counter in the <code>daily_stats</code> table.
        </p>
        <p className="text-gray-600 dark:text-gray-300">
          The stacked bar chart shows three categories:
        </p>
        <ul className="list-disc list-inside text-gray-600 dark:text-gray-300 space-y-1 ml-2">
          <li><span className="text-emerald-500 font-semibold">Approved</span> — loans with status APPROVED</li>
          <li><span className="text-red-500 font-semibold">Rejected</span> — loans with status REJECTED</li>
          <li><span className="text-gray-500 font-semibold">Other</span> — APPLIED, SCORING, PROCESSING, COMPLETED, etc.</li>
        </ul>
      </InfoModal>

      <InfoModal open={modal === 'approval'} onClose={() => setModal(null)} title="Approval Rate">
        <SectionLabel icon={Server} label="API Endpoint" />
        <EndpointBadge method="GET" path="/api/v1/analytics/stats/daily" />
        <p className="text-gray-500 dark:text-gray-400">
          Last entry in the daily stats array provides the current day's rate.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          <strong>Approval Rate</strong> = <code>approvedLoans / totalLoans &times; 100</code> for the most recent day.
        </p>
        <p className="text-gray-600 dark:text-gray-300">
          The <strong>delta</strong> (trend arrow) compares today's rate against yesterday's rate.
          Green arrow up = improvement, red arrow down = decline.
        </p>

        <SectionLabel icon={Database} label="Prometheus metric" />
        <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs">
          loan_approval_rate &#123;application="loan-service"&#125;
        </div>
      </InfoModal>

      <InfoModal open={modal === 'latency'} onClose={() => setModal(null)} title="Credit Scoring Latency">
        <SectionLabel icon={Server} label="API Endpoints" />
        <EndpointBadge method="POST" path="/api/v1/score/initiate" />
        <div className="mt-1">
          <EndpointBadge method="GET" path="/api/v1/score/{token}" />
        </div>
        <p className="text-gray-500 dark:text-gray-400">
          Served by <strong>scoring-engine</strong> (Clojure) on port 3000.
          Latency measured by loan-service's <code>ScoringClient</code> via Micrometer timer.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          The scoring engine runs a pure functional pipeline: <code>customer-number &rarr; hash &rarr;
          extract factors &rarr; apply weights &rarr; clamp to 300-850</code>. Computation is O(1) with
          no external lookups.
        </p>
        <p className="text-gray-600 dark:text-gray-300">
          Latency percentiles (P50, P95, P99) are derived from the Prometheus metric:
        </p>
        <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs">
          scoring_latency_seconds_sum / scoring_latency_seconds_count
        </div>
        <p className="text-gray-600 dark:text-gray-300 mt-2">
          The <span className="text-red-500">red dashed line at 500ms</span> is the SLA target.
          If P99 exceeds this, the Resilience4j circuit breaker may trigger.
        </p>
      </InfoModal>

      <InfoModal open={modal === 'daily'} onClose={() => setModal(null)} title="Daily Statistics Table">
        <SectionLabel icon={Server} label="API Endpoint" />
        <EndpointBadge method="GET" path="/api/v1/analytics/stats/daily" />
        <p className="text-gray-500 dark:text-gray-400">
          Served by <strong>read-model-builder</strong> on port 8084.
        </p>

        <SectionLabel icon={Code2} label="How it's derived" />
        <p className="text-gray-600 dark:text-gray-300">
          Each row represents one day. The <code>DailyStatsProjection</code> consumer processes
          Kafka events and writes aggregates to the <code>daily_stats</code> table in <code>analytics_db</code>.
        </p>
        <ul className="list-disc list-inside text-gray-600 dark:text-gray-300 space-y-1 ml-2">
          <li><strong>Total</strong> — count of all loans created that day</li>
          <li><strong>Approved</strong> — loans that passed scoring (score &ge; 300, no exclusion)</li>
          <li><strong>Rejected</strong> — loans that failed scoring</li>
          <li><strong>Volume</strong> — sum of requested amounts for the day</li>
          <li><strong>Avg Score</strong> — mean credit score from the Clojure scoring engine</li>
          <li><strong>Approval %</strong> — approved / total &times; 100</li>
        </ul>

        <SectionLabel icon={Database} label="Data flow" />
        <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs leading-relaxed">
          loan-service &rarr; event_outbox &rarr; Kafka (loan-events)
          <br />&rarr; read-model-builder (DailyStatsProjection)
          <br />&rarr; analytics_db (daily_stats table)
          <br />&rarr; GET /api/v1/analytics/stats/daily
        </div>
      </InfoModal>

      {/* Per-row derivation modal */}
      <InfoModal
        open={selectedRow !== null}
        onClose={() => setSelectedRow(null)}
        title={`Daily Stats — ${selectedRow?.statDate ?? ''}`}
      >
        {selectedRow && (
          <>
            <SectionLabel icon={Server} label="API Endpoint" />
            <EndpointBadge method="GET" path="/api/v1/analytics/stats/daily" />
            <p className="text-gray-500 dark:text-gray-400">
              Row filtered from <strong>read-model-builder</strong> response for date <code>{selectedRow.statDate}</code>.
            </p>

            <SectionLabel icon={Code2} label="Value Breakdown" />
            <div className="space-y-3">
              <div className="grid grid-cols-2 gap-3">
                <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3">
                  <p className="text-xs text-gray-500 dark:text-gray-400 mb-1">Total Loans</p>
                  <p className="text-lg font-bold font-mono">{selectedRow.totalLoans}</p>
                  <p className="text-xs text-gray-400 mt-1">
                    COUNT(*) FROM loans WHERE created_at::date = '{selectedRow.statDate}'
                  </p>
                </div>
                <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3">
                  <p className="text-xs text-gray-500 dark:text-gray-400 mb-1">Volume (KES)</p>
                  <p className="text-lg font-bold font-mono">{selectedRow.totalAmount.toLocaleString()}</p>
                  <p className="text-xs text-gray-400 mt-1">
                    SUM(amount) for this date
                  </p>
                </div>
              </div>

              <div className="grid grid-cols-3 gap-3">
                <div className="bg-emerald-50 dark:bg-emerald-900/20 rounded-lg p-3">
                  <p className="text-xs text-emerald-600 dark:text-emerald-400 mb-1">Approved</p>
                  <p className="text-lg font-bold font-mono text-emerald-700 dark:text-emerald-300">{selectedRow.approvedLoans}</p>
                  <p className="text-xs text-gray-400 mt-1">score &ge; 300, no exclusion</p>
                </div>
                <div className="bg-red-50 dark:bg-red-900/20 rounded-lg p-3">
                  <p className="text-xs text-red-600 dark:text-red-400 mb-1">Rejected</p>
                  <p className="text-lg font-bold font-mono text-red-700 dark:text-red-300">{selectedRow.rejectedLoans}</p>
                  <p className="text-xs text-gray-400 mt-1">score &lt; 300 or excluded</p>
                </div>
                <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3">
                  <p className="text-xs text-gray-500 dark:text-gray-400 mb-1">Other</p>
                  <p className="text-lg font-bold font-mono">{selectedRow.totalLoans - selectedRow.approvedLoans - selectedRow.rejectedLoans}</p>
                  <p className="text-xs text-gray-400 mt-1">applied, scoring, etc.</p>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="bg-violet-50 dark:bg-violet-900/20 rounded-lg p-3">
                  <p className="text-xs text-violet-600 dark:text-violet-400 mb-1">Avg Score</p>
                  <p className="text-lg font-bold font-mono text-violet-700 dark:text-violet-300">{selectedRow.avgScore}</p>
                  <p className="text-xs text-gray-400 mt-1">AVG(score) — range 300-850</p>
                </div>
                <div className={`rounded-lg p-3 ${selectedRow.approvalRate >= 60 ? 'bg-emerald-50 dark:bg-emerald-900/20' : 'bg-amber-50 dark:bg-amber-900/20'}`}>
                  <p className={`text-xs mb-1 ${selectedRow.approvalRate >= 60 ? 'text-emerald-600 dark:text-emerald-400' : 'text-amber-600 dark:text-amber-400'}`}>Approval Rate</p>
                  <p className={`text-lg font-bold font-mono ${selectedRow.approvalRate >= 60 ? 'text-emerald-700 dark:text-emerald-300' : 'text-amber-700 dark:text-amber-300'}`}>{selectedRow.approvalRate.toFixed(2)}%</p>
                  <p className="text-xs text-gray-400 mt-1">{selectedRow.approvedLoans} / {selectedRow.totalLoans} &times; 100</p>
                </div>
              </div>
            </div>

            <SectionLabel icon={Database} label="Data Pipeline" />
            <div className="bg-gray-50 dark:bg-gray-900 rounded-lg p-3 font-mono text-xs leading-relaxed">
              loan-service &rarr; event_outbox &rarr; Kafka (loan-events)
              <br />&rarr; DailyStatsProjection.handleLoanEvent()
              <br />&rarr; UPSERT daily_stats SET
              <br />&nbsp;&nbsp;total_loans = total_loans + 1,
              <br />&nbsp;&nbsp;approved_loans = CASE WHEN status='APPROVED'...
              <br />&nbsp;&nbsp;WHERE stat_date = '{selectedRow.statDate}'
              <br />&rarr; GET /api/v1/analytics/stats/daily
            </div>
          </>
        )}
      </InfoModal>
    </div>
  );
}
