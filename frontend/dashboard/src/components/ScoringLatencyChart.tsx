import {
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ReferenceLine,
  ResponsiveContainer,
} from 'recharts';

const MOCK_LATENCY = [
  { time: '06:00', p50: 120, p95: 340, p99: 480 },
  { time: '08:00', p50: 145, p95: 380, p99: 520 },
  { time: '10:00', p50: 190, p95: 420, p99: 610 },
  { time: '12:00', p50: 165, p95: 390, p99: 540 },
  { time: '14:00', p50: 130, p95: 350, p99: 490 },
  { time: '16:00', p50: 155, p95: 410, p99: 580 },
  { time: '18:00', p50: 140, p95: 370, p99: 510 },
  { time: '20:00', p50: 110, p95: 310, p99: 440 },
  { time: '22:00', p50: 95, p95: 280, p99: 390 },
];

export default function ScoringLatencyChart() {
  return (
    <div className="card">
      <h3 className="font-semibold text-sm mb-4">Credit Scoring Latency</h3>
      <ResponsiveContainer width="100%" height={300}>
        <LineChart data={MOCK_LATENCY}>
          <CartesianGrid strokeDasharray="3 3" className="opacity-30" />
          <XAxis dataKey="time" tick={{ fontSize: 12 }} />
          <YAxis
            tick={{ fontSize: 12 }}
            label={{ value: 'ms', position: 'insideTopLeft', offset: -5, fontSize: 11 }}
          />
          <Tooltip
            contentStyle={{
              borderRadius: '8px',
              border: 'none',
              boxShadow: '0 4px 12px rgba(0,0,0,0.15)',
            }}
            formatter={(value: number) => [`${value}ms`]}
          />
          <Legend />
          <ReferenceLine
            y={500}
            stroke="#EF4444"
            strokeDasharray="6 4"
            label={{ value: 'Target 500ms', position: 'right', fill: '#EF4444', fontSize: 11 }}
          />
          <Line type="monotone" dataKey="p50" stroke="#10B981" strokeWidth={2} dot={false} name="P50" />
          <Line type="monotone" dataKey="p95" stroke="#F59E0B" strokeWidth={2} dot={false} name="P95" />
          <Line type="monotone" dataKey="p99" stroke="#EF4444" strokeWidth={2} dot={false} name="P99" />
        </LineChart>
      </ResponsiveContainer>
    </div>
  );
}
