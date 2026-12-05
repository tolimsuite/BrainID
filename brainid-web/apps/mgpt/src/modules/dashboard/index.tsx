import { useEffect, useMemo, useState, type ComponentType } from 'react';

import { Link } from '@tanstack/react-router';

import {
  AppWindowIcon,
  Building2Icon,
  CircleAlertIcon,
  Clock3Icon,
  LogInIcon,
  RefreshCwIcon,
  UserPlusIcon,
  UsersIcon,
  UsersRoundIcon
} from 'lucide-react';

import type { Dashboard, ReportPoint } from '@brainid/api-client';
import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  EChart,
  Progress,
  Skeleton,
  toast,
  type EChartProps
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { fetchDashboard } from '../../services/dashboard';
import { describeError } from '../../utils/errors';

type ChartOption = EChartProps['option'];

type MetricCardProps = {
  label: string;
  value: number | undefined;
  icon: ComponentType<{ className?: string }>;
};

function MetricCard({ label, value, icon: Icon }: MetricCardProps) {
  return (
    <Card>
      <CardContent className="flex items-center gap-3">
        <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-brand-soft text-brand">
          <Icon className="size-5" />
        </span>
        <div className="min-w-0">
          <p className="truncate text-xs text-muted-foreground">{label}</p>
          <p className="text-2xl font-semibold tabular-nums">{value ?? 0}</p>
        </div>
      </CardContent>
    </Card>
  );
}

type ChartCardProps = {
  title: string;
  description: string;
  option: ChartOption;
  hasData: boolean;
  className?: string;
};

function ChartCard({ title, description, option, hasData, className }: ChartCardProps) {
  const { t } = useI18n();

  return (
    <Card className={className}>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        <CardDescription>{description}</CardDescription>
      </CardHeader>
      <CardContent>
        {hasData ? (
          <EChart option={option} ariaLabel={title} className="h-64" />
        ) : (
          <div className="grid h-64 place-items-center text-sm text-muted-foreground">
            {t('dashboard.empty')}
          </div>
        )}
      </CardContent>
    </Card>
  );
}

function reportData(points: ReportPoint[] | undefined) {
  return (points ?? []).map((point) => ({
    name: point.appname ?? point.reportstring ?? '',
    value: point.reportcount ?? 0
  }));
}

function RankingList({ items }: { items: { name: string; value: number }[] }) {
  const maximum = Math.max(...items.map((item) => item.value), 1);

  return (
    <div className="space-y-3">
      {items.slice(0, 6).map((item) => (
        <div key={item.name} className="space-y-1.5">
          <div className="flex items-center justify-between gap-2 text-xs">
            <span className="truncate font-medium">{item.name}</span>
            <span className="shrink-0 tabular-nums text-muted-foreground">{item.value}</span>
          </div>
          <Progress
            value={Math.round((item.value / maximum) * 100)}
            aria-label={`${item.name}: ${item.value}`}
          />
        </div>
      ))}
    </div>
  );
}

export function DashboardPage() {
  const { t } = useI18n();
  const [data, setData] = useState<Dashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);

    fetchDashboard()
      .then((dashboard) => {
        if (active) {
          setData(dashboard);
        }
      })
      .catch((dashboardError) => {
        if (!active) {
          return;
        }
        const message = describeError(dashboardError, i18n.t('dashboard.loadFailed'));
        setError(message);
        toast.error(i18n.t('dashboard.loadFailed'), {
          id: 'dashboard-load',
          description: message,
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [reloadNonce]);

  const monthData = useMemo(() => reportData(data?.reportMonth), [data]);
  const hourData = useMemo(() => reportData(data?.reportDayHour), [data]);
  const browserData = useMemo(() => reportData(data?.reportBrowser), [data]);
  const appData = useMemo(
    () =>
      reportData(data?.reportApp)
        .sort((left, right) => right.value - left.value)
        .slice(0, 8),
    [data]
  );
  const provinceData = useMemo(
    () =>
      reportData(data?.reportProvince)
        .sort((left, right) => right.value - left.value)
        .slice(0, 8),
    [data]
  );
  const countryData = useMemo(
    () =>
      reportData(data?.reportCountry)
        .sort((left, right) => right.value - left.value)
        .slice(0, 8),
    [data]
  );

  const trendOption = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'axis' },
      grid: { left: 12, right: 20, top: 20, bottom: 8, containLabel: true },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: monthData.map((point) => point.name)
      },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        {
          type: 'line',
          smooth: true,
          showSymbol: false,
          data: monthData.map((point) => point.value),
          areaStyle: { opacity: 0.14 }
        }
      ]
    }),
    [monthData]
  );

  const hourlyOption = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'axis' },
      grid: { left: 8, right: 12, top: 20, bottom: 8, containLabel: true },
      xAxis: { type: 'category', data: hourData.map((point) => point.name) },
      yAxis: { type: 'value', minInterval: 1 },
      series: [{ type: 'bar', barMaxWidth: 20, data: hourData.map((point) => point.value) }]
    }),
    [hourData]
  );

  const browserOption = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'item' },
      legend: { type: 'scroll', bottom: 0 },
      series: [
        {
          type: 'pie',
          radius: ['45%', '70%'],
          center: ['50%', '44%'],
          label: { show: false },
          data: browserData
        }
      ]
    }),
    [browserData]
  );

  const provinceOption = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'axis' },
      grid: { left: 8, right: 20, top: 12, bottom: 8, containLabel: true },
      xAxis: { type: 'value', minInterval: 1 },
      yAxis: { type: 'category', data: provinceData.map((point) => point.name) },
      series: [{ type: 'bar', barMaxWidth: 18, data: provinceData.map((point) => point.value) }]
    }),
    [provinceData]
  );

  const countryOption = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'item' },
      legend: { type: 'scroll', bottom: 0 },
      series: [
        {
          type: 'pie',
          radius: ['45%', '70%'],
          center: ['50%', '44%'],
          label: { show: false },
          data: countryData
        }
      ]
    }),
    [countryData]
  );

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="space-y-1">
          <Skeleton className="h-8 w-32" />
          <Skeleton className="h-4 w-80" />
        </div>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {Array.from({ length: 4 }).map((_, index) => (
            <Skeleton key={index} className="h-24 rounded-xl" />
          ))}
        </div>
        <div className="grid gap-4 xl:grid-cols-3">
          <Skeleton className="h-80 rounded-xl xl:col-span-2" />
          <Skeleton className="h-80 rounded-xl" />
        </div>
      </div>
    );
  }

  if (error || !data) {
    return (
      <Card>
        <CardContent className="flex flex-col items-center gap-3 py-12 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleAlertIcon className="size-6" />
          </span>
          <p className="text-sm text-muted-foreground">{error ?? t('dashboard.loadFailed')}</p>
          <Button
            type="button"
            variant="outline"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-4" />
            {t('common.retry')}
          </Button>
        </CardContent>
      </Card>
    );
  }

  const metrics = [
    { label: t('dashboard.metrics.dayCount'), value: data.dayCount, icon: LogInIcon },
    { label: t('dashboard.metrics.monthCount'), value: data.monthCount, icon: Clock3Icon },
    { label: t('dashboard.metrics.onlineUsers'), value: data.onlineUsers, icon: UsersIcon },
    { label: t('dashboard.metrics.activeUsers'), value: data.activeUsers, icon: UsersRoundIcon }
  ];

  const resources = [
    {
      label: t('dashboard.metrics.newUsers'),
      value: data.newUsers,
      icon: UserPlusIcon,
      to: '/identity'
    },
    {
      label: t('dashboard.metrics.totalUsers'),
      value: data.totalUsers,
      icon: UsersIcon,
      to: '/identity'
    },
    {
      label: t('dashboard.metrics.totalDepts'),
      value: data.totalDepts,
      icon: Building2Icon,
      to: '/organizations'
    },
    {
      label: t('dashboard.metrics.totalApps'),
      value: data.totalApps,
      icon: AppWindowIcon,
      to: '/applications'
    },
    {
      label: t('dashboard.metrics.totalGroups'),
      value: data.totalGroups,
      icon: UsersRoundIcon,
      to: '/groups'
    }
  ] as const;

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-start justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('dashboard.title')}</h1>
        <div className="flex items-center gap-2">
          <Badge variant="secondary">{t('dashboard.period')}</Badge>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setReloadNonce((value) => value + 1)}
          >
            <RefreshCwIcon className="size-3.5" />
            {t('dashboard.refresh')}
          </Button>
        </div>
      </header>

      <section className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        {metrics.map((metric) => (
          <MetricCard key={metric.label} {...metric} />
        ))}
      </section>

      <section className="grid gap-4 xl:grid-cols-3">
        <ChartCard
          className="xl:col-span-2"
          title={t('dashboard.charts.trend')}
          description={t('dashboard.charts.trendHint')}
          option={trendOption}
          hasData={monthData.length > 0}
        />
        <ChartCard
          title={t('dashboard.charts.hourly')}
          description={t('dashboard.charts.hourlyHint')}
          option={hourlyOption}
          hasData={hourData.length > 0}
        />
      </section>

      <section className="grid gap-4 md:grid-cols-2">
        <ChartCard
          title={t('dashboard.charts.browser')}
          description={t('dashboard.charts.browserHint')}
          option={browserOption}
          hasData={browserData.length > 0}
        />
        <Card>
          <CardHeader>
            <CardTitle>{t('dashboard.charts.app')}</CardTitle>
            <CardDescription>{t('dashboard.charts.appHint')}</CardDescription>
          </CardHeader>
          <CardContent>
            {appData.length > 0 ? (
              <RankingList items={appData} />
            ) : (
              <div className="grid h-64 place-items-center text-sm text-muted-foreground">
                {t('dashboard.empty')}
              </div>
            )}
          </CardContent>
        </Card>
        <ChartCard
          title={t('dashboard.charts.province')}
          description={t('dashboard.charts.provinceHint')}
          option={provinceOption}
          hasData={provinceData.length > 0}
        />
        <ChartCard
          title={t('dashboard.charts.country')}
          description={t('dashboard.charts.countryHint')}
          option={countryOption}
          hasData={countryData.length > 0}
        />
      </section>

      <Card>
        <CardHeader>
          <CardTitle>{t('dashboard.resources.title')}</CardTitle>
          <CardDescription>{t('dashboard.resources.description')}</CardDescription>
        </CardHeader>
        <CardContent>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            {resources.map((resource) => {
              const Icon = resource.icon;
              return (
                <Link
                  key={resource.label}
                  to={resource.to}
                  className="flex items-center gap-3 rounded-lg bg-muted/40 p-3 transition-colors hover:bg-muted focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/50"
                >
                  <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-background text-muted-foreground ring-1 ring-border">
                    <Icon className="size-4" />
                  </span>
                  <div className="min-w-0">
                    <p className="truncate text-xs text-muted-foreground">{resource.label}</p>
                    <p className="text-lg font-semibold tabular-nums">{resource.value ?? '—'}</p>
                  </div>
                </Link>
              );
            })}
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
