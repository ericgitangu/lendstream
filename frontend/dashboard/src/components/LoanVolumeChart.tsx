import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
} from 'recharts';
import type { DailyStats } from '../types/loan';

interface Props {
  stats: DailyStats[];
}

export default function LoanVolumeChart({ stats }: Props) {
  const data = stats.map((s) => ({
    date: s.statDate.slice(5), // MM-DD
    Approved: s.approvedLoans,
    Rejected: s.rejectedLoans,
    Other: s.totalLoans - s.approvedLoans - s.rejectedLoans,
  }));

  return (
    <div className="card">
      <h3 className="font-semibold text-sm mb-4">Daily Loan Volume</h3>
      <ResponsiveContainer width="100%" height={300}>
        <BarChart data={data} barCategoryGap="20%">
          <CartesianGrid strokeDasharray="3 3" className="opacity-30" />
          <XAxis dataKey="date" tick={{ fontSize: 12 }} />
          <YAxis tick={{ fontSize: 12 }} allowDecimals={false} />
          <Tooltip
            contentStyle={{
              borderRadius: '8px',
              border: 'none',
              boxShadow: '0 4px 12px rgba(0,0,0,0.15)',
            }}
          />
          <Legend />
          <Bar dataKey="Approved" stackId="a" fill="#10B981" radius={[0, 0, 0, 0]} />
          <Bar dataKey="Rejected" stackId="a" fill="#EF4444" radius={[0, 0, 0, 0]} />
          <Bar dataKey="Other" stackId="a" fill="#6B7280" radius={[4, 4, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}
