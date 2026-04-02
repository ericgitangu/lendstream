import { TrendingUp, TrendingDown } from 'lucide-react';
import type { DailyStats } from '../types/loan';

interface Props {
  stats: DailyStats[];
}

export default function ApprovalRateCard({ stats }: Props) {
  if (stats.length === 0) {
    return (
      <div className="card flex items-center justify-center h-48 text-gray-400">
        No data
      </div>
    );
  }

  const currentRate = stats[stats.length - 1].approvalRate;
  const prevRate = stats.length > 1 ? stats[stats.length - 2].approvalRate : currentRate;
  const delta = currentRate - prevRate;
  const isUp = delta >= 0;

  return (
    <div className="card flex flex-col items-center justify-center h-full min-h-[200px]">
      <p className="text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider mb-2">
        Approval Rate
      </p>
      <p className="text-5xl font-bold text-gray-900 dark:text-white">
        {currentRate.toFixed(1)}%
      </p>
      <div className={`flex items-center gap-1 mt-3 text-sm font-medium ${isUp ? 'text-emerald-600 dark:text-emerald-400' : 'text-red-600 dark:text-red-400'}`}>
        {isUp ? <TrendingUp size={16} /> : <TrendingDown size={16} />}
        <span>{isUp ? '+' : ''}{delta.toFixed(1)}%</span>
        <span className="text-gray-400 font-normal ml-1">vs prev day</span>
      </div>
      <p className="text-xs text-gray-400 mt-2">Last 7 days</p>
    </div>
  );
}
