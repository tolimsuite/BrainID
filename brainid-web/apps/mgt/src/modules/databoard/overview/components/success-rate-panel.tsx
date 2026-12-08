import { i18n } from "../../../../i18n";
import { Panel } from "../../../../components/charts/panel";
import { ProgressRing } from "./progress-ring";

interface SuccessRatePanelProps {
  failures: number;
  rate: number;
  successes: number;
}

export function SuccessRatePanel({ failures, rate, successes }: Readonly<SuccessRatePanelProps>) {
  return (
    <Panel
      description={i18n.t("console.overview.successRate.description")}
      title={i18n.t("console.overview.successRate.title")}
    >
      <div className="flex flex-1 flex-col justify-center">
        <ProgressRing percent={rate} />
        <p className="mt-3 text-center text-xs text-muted-foreground">
          {i18n.t("console.overview.successRate.summary", {
            successes: i18n.formatNumber(successes),
            failures: i18n.formatNumber(failures)
          })}
        </p>
      </div>
    </Panel>
  );
}