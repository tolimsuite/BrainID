import { Card } from '@brainid/share-ui';

import { useI18n } from '../../i18n';
import type { SecurityReport } from '../../services/security-dashboard';

export function EventTypesPanel({ report }: { report: SecurityReport | null }) {
  const { t } = useI18n();
  const byType = report?.events?.byType ?? [];

  return (
    <Card className="p-4">
      <p className="text-sm font-medium">{t('securityDashboard.eventsByType')}</p>
      <div className="mt-3 flex flex-wrap gap-2">
        {byType.length === 0 ? (
          <p className="text-xs text-muted-foreground">{t('common.empty')}</p>
        ) : (
          byType.map((entry) => (
            <span
              key={entry.type}
              className="rounded-md border border-border bg-muted/40 px-2 py-1 text-xs"
            >
              {entry.type} · {entry.count}
            </span>
          ))
        )}
      </div>
    </Card>
  );
}
