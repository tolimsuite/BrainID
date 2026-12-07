import { ShieldAlertIcon } from 'lucide-react';

import { Card, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../i18n';
import type { Milestone } from '../../services/security-dashboard';
import { formatDate } from '../../utils/date';

export function MilestonesPanel({ milestones }: { milestones: Milestone[] }) {
  const { t, locale } = useI18n();

  return (
    <Card className="p-4">
      <p className="text-sm font-medium">{t('securityDashboard.milestones')}</p>
      <div className="mt-3 grid gap-2 sm:grid-cols-2">
        {milestones.length === 0 ? (
          <p className="text-xs text-muted-foreground">{t('common.empty')}</p>
        ) : (
          milestones.map((milestone) => (
            <div
              key={milestone.key}
              className="flex items-center justify-between rounded-md border border-border px-3 py-2"
            >
              <div className="flex items-center gap-2">
                <ShieldAlertIcon className="size-4 text-muted-foreground" />
                <span className="text-sm">{milestone.label}</span>
              </div>
              <div className="text-right text-xs text-muted-foreground">
                <StatusBadge tone={milestone.achieved ? 'success' : 'neutral'}>
                  {milestone.achieved
                    ? t('securityDashboard.achieved')
                    : t('securityDashboard.pending')}
                </StatusBadge>
                {milestone.achievedAt ? (
                  <p className="mt-1">{formatDate(milestone.achievedAt, locale)}</p>
                ) : null}
              </div>
            </div>
          ))
        )}
      </div>
    </Card>
  );
}
