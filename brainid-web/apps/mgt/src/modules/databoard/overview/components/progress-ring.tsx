import { cn } from "@brainid/share-ui";

interface ProgressRingProps {
  className?: string;
  percent: number;
}

const RADIUS = 40;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

export function ProgressRing({ className, percent }: Readonly<ProgressRingProps>) {
  const clamped = Math.min(Math.max(percent, 0), 100);
  const length = (clamped / 100) * CIRCUMFERENCE;

  return (
    <div className={cn("relative mx-auto size-32", className)}>
      <svg aria-hidden="true" className="size-full" viewBox="0 0 100 100">
        <circle cx="50" cy="50" fill="none" r={RADIUS} stroke="var(--muted)" strokeWidth="9" />
        <circle
          cx="50"
          cy="50"
          fill="none"
          r={RADIUS}
          stroke="var(--chart-2)"
          strokeDasharray={`${length} ${CIRCUMFERENCE}`}
          strokeLinecap="round"
          strokeWidth="9"
          transform="rotate(-90 50 50)"
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-2xl font-semibold tabular-nums">{clamped}%</span>
      </div>
    </div>
  );
}