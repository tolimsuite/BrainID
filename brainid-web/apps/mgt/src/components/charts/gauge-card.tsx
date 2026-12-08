import { i18n } from "../../i18n";

interface GaugeCardProps {
  caption?: string;
  displayValue: string;
  percent: number;
  title: string;
}

export function GaugeCard({ caption, displayValue, percent, title }: Readonly<GaugeCardProps>) {
  const clamped = Math.min(Math.max(percent, 0), 100);
  const angle = -90 + (clamped / 100) * 180;

  return (
    <section className="flex flex-col rounded-xl border border-border bg-card p-5 text-card-foreground shadow-sm">
      <p className="text-sm text-muted-foreground">{title}</p>
      <div className="mx-auto mt-2 w-full max-w-52">
        <svg aria-label={`${title} ${displayValue}`} role="img" viewBox="0 0 200 124">
          <path
            d="M20 100 A80 80 0 0 1 180 100"
            fill="none"
            pathLength={100}
            stroke="var(--muted)"
            strokeLinecap="round"
            strokeWidth="10"
          />
          <path
            d="M20 100 A80 80 0 0 1 180 100"
            fill="none"
            pathLength={100}
            stroke="var(--chart-2)"
            strokeDasharray={`${clamped} 100`}
            strokeLinecap="round"
            strokeWidth="10"
          />
          <line
            stroke="var(--chart-2)"
            strokeLinecap="round"
            strokeWidth="3"
            transform={`rotate(${angle} 100 100)`}
            x1="100"
            x2="100"
            y1="100"
            y2="38"
          />
          <circle cx="100" cy="100" fill="var(--chart-2)" r="5" />
          <text
            className="fill-foreground text-[26px] font-semibold"
            textAnchor="middle"
            x="100"
            y="88"
          >
            {displayValue}
          </text>
        </svg>
      </div>
      {caption ? (
        <p className="mt-1 text-center text-xs text-muted-foreground">{caption}</p>
      ) : (
        <span className="sr-only">{i18n.t("console.common.liveUsage")}</span>
      )}
    </section>
  );
}