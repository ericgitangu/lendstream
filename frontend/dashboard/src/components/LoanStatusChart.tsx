import { PieChart, Pie, Cell, Legend, ResponsiveContainer, Tooltip } from 'recharts';
import type { Loan, LoanStatus } from '../types/loan';

const STATUS_COLORS: Record<string, string> = {
  APPROVED: '#10B981',
  REJECTED: '#EF4444',
  PROCESSING: '#F59E0B',
  SCORING: '#FB923C',
  COMPLETED: '#3B82F6',
  APPLIED: '#6B7280',
  FAILED: '#DC2626',
  CANCELLED: '#9CA3AF',
  DELINQUENT: '#F97316',
};

interface Props {
  loans: Loan[];
}

export default function LoanStatusChart({ loans }: Props) {
  const counts: Record<string, number> = {};
  loans.forEach((l) => {
    counts[l.status] = (counts[l.status] || 0) + 1;
  });

  const data = Object.entries(counts)
    .map(([name, value]) => ({ name, value, pct: Math.round((value / loans.length) * 100) }))
    .sort((a, b) => b.value - a.value);

  if (data.length === 0) {
    return (
      <div className="card flex items-center justify-center h-64 text-gray-400">
        No data
      </div>
    );
  }

  return (
    <div className="card">
      <h3 className="font-semibold text-sm mb-4">Loan Status Distribution</h3>
      <ResponsiveContainer width="100%" height={300}>
        <PieChart>
          <Pie
            data={data}
            cx="50%"
            cy="45%"
            innerRadius={55}
            outerRadius={90}
            paddingAngle={3}
            dataKey="value"
            label={false}
          >
            {data.map((entry) => (
              <Cell
                key={entry.name}
                fill={STATUS_COLORS[entry.name as LoanStatus] || '#6B7280'}
                stroke="transparent"
              />
            ))}
          </Pie>
          <Tooltip
            contentStyle={{
              borderRadius: '10px',
              border: 'none',
              boxShadow: '0 4px 20px rgba(0,0,0,0.15)',
              fontSize: '13px',
            }}
            formatter={(value: number, name: string) => [`${value} loans (${Math.round((value / loans.length) * 100)}%)`, name]}
          />
          <Legend
            verticalAlign="bottom"
            layout="horizontal"
            align="center"
            iconType="circle"
            iconSize={8}
            formatter={(value: string) => {
              const item = data.find(d => d.name === value);
              return (
                <span className="text-xs text-gray-600 dark:text-gray-300 ml-1">
                  {value} ({item?.value ?? 0})
                </span>
              );
            }}
          />
        </PieChart>
      </ResponsiveContainer>
    </div>
  );
}
