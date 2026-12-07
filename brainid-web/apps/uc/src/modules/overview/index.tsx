import { UcShell } from '../../components/uc-shell';
import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { useI18n } from '../../i18n';
import { OverviewLoadError } from './components/overview-load-error';
import { OverviewSkeleton } from './components/overview-skeleton';
import { QuickActions } from './components/quick-actions';
import { RecentDevices } from './components/recent-devices';
import { RecentTokens } from './components/recent-tokens';
import { SecuritySummary } from './components/security-summary';
import { WelcomeCard } from './components/welcome-card';
import { useOverview } from './hooks/use-overview';

export function OverviewPage() {
  const { t } = useI18n();
  const { load, retry } = useOverview();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  return (
    <UcShell>
      <div ref={scope} className="space-y-4">
        <header className="space-y-1">
          <h1 className="font-heading text-2xl font-semibold">{t('overview.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('overview.description')}</p>
        </header>

        {load.status === 'loading' ? <OverviewSkeleton /> : null}

        {load.status === 'failed' ? (
          <OverviewLoadError message={t('overview.loadFailed')} onRetry={retry} />
        ) : null}

        {load.status === 'ready' ? (
          <>
            {load.partial ? (
              <OverviewLoadError message={t('overview.partialFailed')} onRetry={retry} />
            ) : null}
            <WelcomeCard profile={load.snapshot.profile} />
            <SecuritySummary
              mfa={load.snapshot.mfa}
              passkeys={load.snapshot.passkeys}
              devices={load.snapshot.devices}
              tokens={load.snapshot.tokens}
            />
            <div className="grid gap-4 lg:grid-cols-2">
              <RecentDevices devices={load.snapshot.devices} />
              <RecentTokens tokens={load.snapshot.tokens} />
            </div>
            <QuickActions />
          </>
        ) : null}
      </div>
    </UcShell>
  );
}
