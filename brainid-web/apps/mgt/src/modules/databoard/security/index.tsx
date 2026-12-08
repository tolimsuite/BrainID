import { useState } from "react";

import { StatTile } from "../../../components/charts/stat-tile";
import { MgtPage } from "../../../components/mgt-page";
import { RefreshInterval } from "../../../components/refresh-interval";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { FailureReasonsPanel } from "./components/failure-reasons-panel";
import { FailureTrendPanel } from "./components/failure-trend-panel";
import { RecentFailuresPanel } from "./components/recent-failures-panel";
import { SecurityError } from "./components/security-error";
import { SecurityEventsPanel } from "./components/security-events-panel";
import { SecuritySkeleton } from "./components/security-skeleton";
import { TopFailedAccountsPanel } from "./components/top-failed-accounts-panel";
import { useSecurityDashboard } from "./hooks/use-security-dashboard";

export function SecurityDashboardPage() {
  useLocale();
  const [days, setDays] = useState<7 | 30>(30);
  const [refreshMillis, setRefreshMillis] = useState(30_000);
  const { data, error, loading, reload } = useSecurityDashboard(days, refreshMillis);

  return (
    <MgtPage
      actions={<RefreshInterval onChange={setRefreshMillis} value={refreshMillis} />}
      title={i18n.t("console.security.title")}
    >
      {error ? (
        <SecurityError onRetry={reload} />
      ) : loading && data === null ? (
        <SecuritySkeleton />
      ) : data ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-flow-dense lg:grid-cols-4">
          <FailureTrendPanel days={days} trend={data.failureTrend} onDaysChange={setDays} />
          <StatTile
            label={i18n.t("console.security.stats.failures")}
            value={i18n.formatNumber(Number(data.failures))}
          />
          <StatTile
            label={i18n.t("console.security.stats.todayFailures")}
            value={i18n.formatNumber(Number(data.todayFailures))}
          />
          <FailureReasonsPanel items={data.failureReasons} />
          <SecurityEventsPanel items={data.securityEvents} />
          <RecentFailuresPanel items={data.recentFailures} />
          <TopFailedAccountsPanel items={data.topFailedAccounts} />
        </div>
      ) : null}
    </MgtPage>
  );
}