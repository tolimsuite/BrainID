import { cn } from "@brainid/share-ui";

interface AreaChartProps {
  className?: string;
  labels: string[];
  points: number[];
}

export function AreaChart({ className, labels, points }: Readonly<AreaChartProps>) {
  const width = 600;
  const height = 220;
  const min = Math.min(...points);
  const max = Math.max(...points);
  const span = max - min || 1;
  const step = points.length > 1 ? width / (points.length - 1) : width;
  const coordinates = points.map((value, index) => ({
    x: index * step,
    y: height - 12 - ((value - min) / span) * (height - 32)
  }));
  const line = smoothPath(coordinates);
  const area = `${line} L${width},${height} L0,${height} Z`;

  return (
    <div className={cn("flex flex-col", className)}>
      <svg
        aria-hidden="true"
        className="block h-full w-full flex-1"
        preserveAspectRatio="none"
        viewBox={`0 0 ${width} ${height}`}
      >
        <defs>
          <linearGradient id="overview-area-fill" x1="0" x2="0" y1="0" y2="1">
            <stop offset="0%" stopColor="var(--chart-2)" stopOpacity="0.28" />
            <stop offset="100%" stopColor="var(--chart-2)" stopOpacity="0.02" />
          </linearGradient>
        </defs>
        <path d={area} fill="url(#overview-area-fill)" />
        <path
          d={line}
          fill="none"
          stroke="var(--chart-2)"
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeWidth="2.5"
          vectorEffect="non-scaling-stroke"
        />
      </svg>
      <div className="mt-3 flex justify-between text-xs text-muted-foreground">
        {labels.map((label) => (
          <span key={label}>{label}</span>
        ))}
      </div>
    </div>
  );
}

function smoothPath(points: { x: number; y: number }[]): string {
  if (points.length === 0) {
    return "";
  }
  let path = `M${points[0].x},${points[0].y}`;
  for (let index = 1; index < points.length; index += 1) {
    const previous = points[index - 1];
    const current = points[index];
    const controlX = (previous.x + current.x) / 2;
    path += ` C${controlX},${previous.y} ${controlX},${current.y} ${current.x},${current.y}`;
  }
  return path;
}