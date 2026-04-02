interface Props {
  score: number;
  size?: number;
}

export default function CreditScoreGauge({ score, size = 180 }: Props) {
  const hasScore = score != null && score > 0;
  const min = 0;
  const max = 850;
  const clamped = hasScore ? Math.max(min, Math.min(max, score)) : min;
  const pct = hasScore ? clamped / max : 0;

  // Arc runs from 135deg to 405deg (270deg total)
  const radius = (size - 20) / 2;
  const cx = size / 2;
  const cy = size / 2;
  const strokeWidth = 14;

  const startAngle = 135;
  const endAngle = 405;
  const totalArc = endAngle - startAngle;

  const toXY = (angle: number) => {
    const rad = (angle * Math.PI) / 180;
    return {
      x: cx + radius * Math.cos(rad),
      y: cy + radius * Math.sin(rad),
    };
  };

  const describeArc = (start: number, end: number) => {
    const s = toXY(start);
    const e = toXY(end);
    const largeArc = end - start > 180 ? 1 : 0;
    return `M ${s.x} ${s.y} A ${radius} ${radius} 0 ${largeArc} 1 ${e.x} ${e.y}`;
  };

  const valueAngle = startAngle + pct * totalArc;

  // Color based on score
  let color = '#6B7280'; // gray when no score
  let label = 'Pending';
  if (hasScore) {
    color = '#EF4444'; // red
    if (score >= 650) color = '#10B981'; // green
    else if (score >= 500) color = '#F59E0B'; // yellow

    label = 'Poor';
    if (score >= 750) label = 'Excellent';
    else if (score >= 650) label = 'Good';
    else if (score >= 500) label = 'Fair';
  }

  return (
    <div className="flex flex-col items-center">
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`}>
        {/* Background track */}
        <path
          d={describeArc(startAngle, endAngle)}
          fill="none"
          stroke="currentColor"
          className="text-gray-200 dark:text-gray-700"
          strokeWidth={strokeWidth}
          strokeLinecap="round"
        />
        {/* Value arc */}
        {pct > 0.01 && (
          <path
            d={describeArc(startAngle, valueAngle)}
            fill="none"
            stroke={color}
            strokeWidth={strokeWidth}
            strokeLinecap="round"
          />
        )}
        {/* Score text */}
        <text
          x={cx}
          y={cy - 4}
          textAnchor="middle"
          className="fill-gray-900 dark:fill-white"
          fontSize={size * 0.22}
          fontWeight="bold"
        >
          {score}
        </text>
        <text
          x={cx}
          y={cy + size * 0.12}
          textAnchor="middle"
          fill={color}
          fontSize={size * 0.09}
          fontWeight="600"
        >
          {label}
        </text>
        {/* Min/Max labels */}
        <text
          x={toXY(startAngle).x + 6}
          y={toXY(startAngle).y + 16}
          textAnchor="middle"
          className="fill-gray-400"
          fontSize={10}
        >
          {min}
        </text>
        <text
          x={toXY(endAngle).x - 6}
          y={toXY(endAngle).y + 16}
          textAnchor="middle"
          className="fill-gray-400"
          fontSize={10}
        >
          {max}
        </text>
      </svg>
      <p className="text-xs text-gray-500 dark:text-gray-400 -mt-2">Credit Score</p>
    </div>
  );
}
