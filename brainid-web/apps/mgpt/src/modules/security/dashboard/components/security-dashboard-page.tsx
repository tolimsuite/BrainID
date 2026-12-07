import { Skeleton } from '@brainid/share-ui';

import { EventTypesPanel } from '../../../../components/security-report/event-types-panel';
import { FailedLoginCharts } from '../../../../components/security-report/failed-login-charts';
import { MilestonesPanel } from '../../../../components/security-report/milestones-panel';
import { ReportCards } from '../../../../components/security-report/report-cards';
import { RiskyLoginsChart } from '../../../../components/security-report/risky-logins-chart';
import { SecurityPosturePanel } from '../../../../components/security-report/security-posture';
import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useSecurityReport } from '../../../../hooks/use-security-report';
import { useI18n } from '../../../../i18n';

export function SecurityDashboardPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const { report, milestones, loading } = useSecurityReport();

  if (loading) {
    return (
      <div ref={scope} className="space-y-6">
        <Skeleton className="h-8 w-48" />
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {Array.from({ length: 4 }).map((_, index) => (
            <Skeleton key={index} className="h-24 rounded-xl" />
          ))}
        </div>
        <Skeleton className="h-72 w-full" />
      </div>
    );
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('securityDashboard.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('securityDashboard.description')}</p>
      </header>

      <ReportCards report={report} />
      <SecurityPosturePanel report={report} />
      <FailedLoginCharts report={report} />
      <RiskyLoginsChart report={report} />
      <MilestonesPanel milestones={milestones} />
      <EventTypesPanel report={report} />
    </div>
  );
}
