import { ArrowUpRightIcon, BlocksIcon } from 'lucide-react';

import { Card, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { ApplicationSummary } from '../../../../services/app-admin';

export function AppCard({ app }: { app: ApplicationSummary }) {
  const { t } = useI18n();

  const content = (
    <Card className="h-full p-5 transition-colors group-hover:border-foreground/20">
      <div className="flex items-start gap-3">
        <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-brand-soft text-brand">
          <BlocksIcon className="size-5" />
        </span>
        <div className="min-w-0 flex-1 space-y-1">
          <div className="flex items-start justify-between gap-2">
            <p className="truncate font-medium">{app.appName || app.id}</p>
            {app.loginUrl ? (
              <ArrowUpRightIcon className="mt-0.5 size-4 shrink-0 text-muted-foreground" />
            ) : null}
          </div>
          {app.description ? (
            <p className="line-clamp-2 text-xs text-muted-foreground">{app.description}</p>
          ) : null}
        </div>
      </div>
      <div className="mt-4 flex flex-wrap items-center gap-2">
        {app.protocol ? <StatusBadge tone="info">{app.protocol}</StatusBadge> : null}
        <StatusBadge tone={app.status === 1 ? 'success' : 'neutral'}>
          {app.status === 1 ? t('risk.status.active') : t('risk.status.disabled')}
        </StatusBadge>
      </div>
    </Card>
  );

  if (!app.loginUrl) {
    return <div className="group">{content}</div>;
  }

  return (
    <a
      href={app.loginUrl}
      target="_blank"
      rel="noreferrer"
      className="group block rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
      aria-label={app.appName || app.id}
    >
      {content}
    </a>
  );
}
