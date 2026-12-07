import { Skeleton } from '@brainid/share-ui';

import { EventTypesPanel } from '../../../../components/security-report/event-types-panel';
import { FailedLoginCharts } from '../../../../components/security-report/failed-login-charts';
import { MilestonesPanel } from '../../../../components/security-report/milestones-panel';
import { ReportCards } from '../../../../components/security-report/report-cards';
import { RiskyLoginsChart } from '../../../../components/security-report/risky-logins-chart';
import { SecurityPosturePanel } from '../../../../components/security-report/security-posture';
import { useSecurityReport } from '../../../../hooks/use-security-report';

export function SecurityOverview() {
  const { report, milestones, loading } = useSecurityReport();

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {Array.from({ length: 4 }).map((_, index) => (
            <Skeleton key={index} className="h-24 rounded-xl" />
          ))}
        </div>
        <Skeleton className="h-40 w-full" />
        <Skeleton className="h-72 w-full" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <ReportCards report={report} />
      <SecurityPosturePanel report={report} />
      <FailedLoginCharts report={report} />
      <RiskyLoginsChart report={report} />
      <MilestonesPanel milestones={milestones} />
      <EventTypesPanel report={report} />
    </div>
  );
}
