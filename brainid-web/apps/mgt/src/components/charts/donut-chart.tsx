interface DonutSlice {
  color: string;
  label: string;
  value: number;
}

interface DonutChartProps {
  centerLabel: string;
  centerValue: string;
  slices: DonutSlice[];
}

const RADIUS = 42;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

export function DonutChart({ centerLabel, centerValue, slices }: Readonly<DonutChartProps>) {
  const total = slices.reduce((sum, slice) => sum + slice.value, 0) || 1;
  let offset = 0;

  return (
    <div className="relative mx-auto size-40">
      <svg aria-hidden="true" className="size-full" viewBox="0 0 120 120">
        <circle cx="60" cy="60" fill="none" r={RADIUS} stroke="var(--muted)" strokeWidth="14" />
        {slices.map((slice) => {
          const length = (slice.value / total) * CIRCUMFERENCE;
          const dashOffset = -offset;
          offset += length;
          return (
            <circle
              cx="60"
              cy="60"
              fill="none"
              key={slice.label}
              r={RADIUS}
              stroke={slice.color}
              strokeDasharray={`${Math.max(length - 2, 0)} ${CIRCUMFERENCE}`}
              strokeDashoffset={dashOffset}
              strokeWidth="14"
              transform="rotate(-90 60 60)"
            />
          );
        })}
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-lg font-semibold tabular-nums">{centerValue}</span>
        <span className="text-xs text-muted-foreground">{centerLabel}</span>
      </div>
    </div>
  );
}