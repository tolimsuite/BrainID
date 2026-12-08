import { useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { RefreshInterval } from "../../../components/refresh-interval";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { ApplicationUsagePanel } from "./components/application-usage-panel";
import { DailyLoginsPanel } from "./components/daily-logins-panel";
import { DashboardError } from "./components/dashboard-error";
import { DashboardSkeleton } from "./components/dashboard-skeleton";
import { DevicesPanel } from "./components/devices-panel";
import { LoginMethodsPanel } from "./components/login-methods-panel";
import { MiniBars } from "./components/mini-bars";
import { RecentLoginsPanel } from "./components/recent-logins-panel";
import { StatTile } from "../../../components/charts/stat-tile";
import { SuccessRatePanel } from "./components/success-rate-panel";
import { TrendPanel } from "./components/trend-panel";
import { useDashboard } from "./hooks/use-dashboard";
import { lastValues, trendSuccessValues } from "./model";

export function OverviewPage() {
  useLocale();
  const [days, setDays] = useState<7 | 30>(30);
  const [refreshMillis, setRefreshMillis] = useState(30_000);
  const { data, error, loading, reload } = useDashboard(days, refreshMillis);

  return (
    <MgtPage
      actions={<RefreshInterval onChange={setRefreshMillis} value={refreshMillis} />}
      title={i18n.t("console.overview.title")}
    >
      {error ? (
        <DashboardError onRetry={reload} />
      ) : loading && data === null ? (
        <DashboardSkeleton />
      ) : data ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-flow-dense lg:grid-cols-4">
          <TrendPanel days={days} trend={data.trend} onDaysChange={setDays} />

          <StatTile
            hint={i18n.t("console.overview.stats.newInRange", {
              count: i18n.formatNumber(Number(data.newAccounts)),
              days
            })}
            label={i18n.t("console.overview.stats.accounts")}
            value={i18n.formatNumber(Number(data.accounts))}
          />
          <StatTile
            hint={i18n.t("console.overview.stats.newInRange", {
              count: i18n.formatNumber(Number(data.newTenants)),
              days
            })}
            label={i18n.t("console.overview.stats.tenants")}
            value={i18n.formatNumber(Number(data.tenants))}
          />
          <StatTile
            hint={i18n.t("console.overview.stats.newInRange", {
              count: i18n.formatNumber(Number(data.newApplications)),
              days
            })}
            label={i18n.t("console.overview.stats.applications")}
            value={i18n.formatNumber(Number(data.applications))}
          />
          <StatTile
            hint={i18n.t("console.overview.stats.todayLoginsHint")}
            label={i18n.t("console.overview.stats.todayLogins")}
            value={i18n.formatNumber(Number(data.todayLogins))}
          >
            <MiniBars values={lastValues(trendSuccessValues(data.trend), 7)} />
          </StatTile>

          <SuccessRatePanel
            failures={Number(data.failures)}
            rate={data.successRate}
            successes={Number(data.successes)}
          />
          <LoginMethodsPanel items={data.loginMethods} />
          <DevicesPanel items={data.devices} />
          <ApplicationUsagePanel items={data.applicationUsage} />
          <DailyLoginsPanel trend={data.trend} />
          <RecentLoginsPanel items={data.recentLogins} />
        </div>
      ) : null}
    </MgtPage>
  );
}