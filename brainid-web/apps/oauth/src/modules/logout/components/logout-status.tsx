import { Button, Skeleton } from '@brainid/share-ui';
import { CircleAlertIcon, CircleCheckIcon, Loader2Icon } from 'lucide-react';

import { StatusLayout } from '../../../components/status-layout';
import { useI18n } from '../../../i18n';
import type { LogoutStatus } from '../hooks/use-logout';

type LogoutStatusViewProps = {
  status: LogoutStatus;
  onRetry: () => void;
  onBack: () => void;
};

export function LogoutStatusView({ status, onRetry, onBack }: LogoutStatusViewProps) {
  const { t } = useI18n();

  return (
    <StatusLayout>
      {status === 'done' ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
            <CircleCheckIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('logout.done')}</h1>
            <p className="text-sm text-muted-foreground">{t('logout.subtitle')}</p>
          </div>
          <Button variant="brand" className="mt-2 px-8" onClick={onBack}>
            {t('logout.back')}
          </Button>
        </div>
      ) : status === 'failed' ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleAlertIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('logout.failedTitle')}</h1>
            <p className="text-sm text-muted-foreground">{t('logout.failed')}</p>
          </div>
          <div className="mt-2 flex flex-col gap-2 sm:flex-row">
            <Button variant="brand" className="px-6" onClick={onRetry}>
              {t('logout.retry')}
            </Button>
            <Button variant="outline" onClick={onBack}>
              {t('logout.back')}
            </Button>
          </div>
        </div>
      ) : (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-muted text-muted-foreground">
            <Loader2Icon className="size-6 animate-spin" />
          </span>
          <p className="text-sm text-muted-foreground">{t('logout.processing')}</p>
          <Skeleton className="h-9 w-full" />
        </div>
      )}
    </StatusLayout>
  );
}
