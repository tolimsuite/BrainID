import { Button, Skeleton } from '@brainid/share-ui';
import { CircleAlertIcon, CircleCheckIcon, Loader2Icon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
import { StatusLayout } from '../../../components/status-layout';
import { StatusIcon } from '../../../components/status-icon';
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
          <AuthPageHeader
            tone="success"
            icon={<CircleCheckIcon className="size-6" />}
            title={t('logout.done')}
            description={t('logout.subtitle')}
          />
          <Button variant="brand" className="mt-2 px-8" onClick={onBack}>
            {t('logout.back')}
          </Button>
        </div>
      ) : status === 'failed' ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <AuthPageHeader
            tone="danger"
            icon={<CircleAlertIcon className="size-6" />}
            title={t('logout.failedTitle')}
            description={t('logout.failed')}
          />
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
          <StatusIcon tone="muted">
            <Loader2Icon className="size-6 animate-spin" />
          </StatusIcon>
          <p className="text-sm text-muted-foreground">{t('logout.processing')}</p>
          <Skeleton className="h-9 w-full" />
        </div>
      )}
    </StatusLayout>
  );
}
