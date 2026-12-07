import { Card, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../i18n';
import type { SecurityReport } from '../../services/security-dashboard';

export function ReportCards({ report }: { report: SecurityReport | null }) {
  const { t } = useI18n();

  return (
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      <Card className="p-4">
        <p className="text-xs text-muted-foreground">{t('securityDashboard.activeSessions')}</p>
        <p className="mt-2 text-2xl font-semibold">{report?.activeSessions ?? 0}</p>
      </Card>
      <Card className="p-4">
        <p className="text-xs text-muted-foreground">{t('securityDashboard.mfaAdoption')}</p>
        <p className="mt-2 text-2xl font-semibold">{report?.mfaAdoption?.percentage ?? 0}%</p>
        <p className="text-xs text-muted-foreground">
          {report?.mfaAdoption?.usersWithMfa ?? 0} / {report?.mfaAdoption?.totalActiveUsers ?? 0}
        </p>
      </Card>
      <Card className="p-4">
        <p className="text-xs text-muted-foreground">{t('securityDashboard.riskyLogins')}</p>
        <div className="mt-2 flex items-center gap-2 text-sm">
          <StatusBadge tone="warning">L {report?.riskyLogins?.low ?? 0}</StatusBadge>
          <StatusBadge tone="warning">M {report?.riskyLogins?.medium ?? 0}</StatusBadge>
          <StatusBadge tone="danger">H {report?.riskyLogins?.high ?? 0}</StatusBadge>
        </div>
      </Card>
      <Card className="p-4">
        <p className="text-xs text-muted-foreground">{t('securityDashboard.invitations')}</p>
        <p className="mt-2 text-sm">
          {t('securityDashboard.pending')}: {report?.invitations?.pending ?? 0}
        </p>
        <p className="text-sm">
          {t('securityDashboard.accepted')}: {report?.invitations?.accepted ?? 0}
        </p>
      </Card>
    </div>
  );
}
