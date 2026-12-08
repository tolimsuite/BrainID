import { cn } from "@brainid/share-ui";

export interface LineSeries {
  color: string;
  values: number[];
}

interface LineChartProps {
  className?: string;
  formatY?: (value: number) => string;
  labels: string[];
  max: number;
  series: LineSeries[];
}

const WIDTH = 600;
const HEIGHT = 160;
const PADDING = 28;

export function LineChart({ className, formatY, labels, max, series }: Readonly<LineChartProps>) {
  const pointCount = Math.max(...series.map((entry) => entry.values.length), 0);
  const safeMax = max <= 0 ? 1 : max;
  const stepX =
    pointCount > 1 ? (WIDTH - PADDING * 2) / (pointCount - 1) : WIDTH - PADDING * 2;
  const toY = (value: number) =>
    HEIGHT - PADDING - (Math.min(Math.max(value, 0), safeMax) / safeMax) * (HEIGHT - PADDING * 2);
  const gridLines = [0, 0.5, 1];

  return (
    <div className={cn("flex flex-col", className)}>
      <svg aria-hidden="true" className="block w-full" viewBox={`0 0 ${WIDTH} ${HEIGHT}`}>
        {gridLines.map((ratio) => {
          const y = HEIGHT - PADDING - ratio * (HEIGHT - PADDING * 2);
          return (
            <g key={ratio}>
              <line
                stroke="var(--border)"
                strokeDasharray="3 4"
                strokeWidth="1"
                x1={PADDING}
                x2={WIDTH - PADDING}
                y1={y}
                y2={y}
              />
              <text className="fill-muted-foreground text-[10px]" x={4} y={y + 3}>
                {formatY ? formatY(safeMax * ratio) : Math.round(safeMax * ratio)}
              </text>
            </g>
          );
        })}
        {series.map((entry, seriesIndex) => (
          <polyline
            fill="none"
            key={seriesIndex}
            points={entry.values
              .map((value, index) => `${PADDING + index * stepX},${toY(value)}`)
              .join(" ")}
            stroke={entry.color}
            strokeLinecap="round"
            strokeLinejoin="round"
            strokeWidth="2"
          />
        ))}
      </svg>
      <div className="mt-1 flex justify-between pr-2 pl-7 text-[10px] text-muted-foreground">
        {labels.map((label) => (
          <span key={label}>{label}</span>
        ))}
      </div>
    </div>
  );
}