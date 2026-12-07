import { Button, Skeleton } from '@brainid/share-ui';
import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
import { OAuthShell } from '../../../components/oauth-shell';
import { StatusIcon } from '../../../components/status-icon';
import { useI18n } from '../../../i18n';

type TrustStatusProps = {
  failed: boolean;
  onBack: () => void;
};

export function TrustStatus({ failed, onBack }: TrustStatusProps) {
  const { t } = useI18n();

  return (
    <OAuthShell>
      {failed ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <AuthPageHeader
            tone="danger"
            icon={<CircleAlertIcon className="size-6" />}
            title={t('error.title')}
            description={t('trust.failed')}
          />
          <Button variant="brand" className="mt-2 w-full" onClick={onBack}>
            {t('error.back')}
          </Button>
        </div>
      ) : (
        <div className="flex flex-col items-center gap-3 text-center">
          <StatusIcon tone="muted">
            <Loader2Icon className="size-6 animate-spin" />
          </StatusIcon>
          <p className="text-sm text-muted-foreground">{t('trust.processing')}</p>
          <div className="w-full space-y-2">
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </div>
        </div>
      )}
    </OAuthShell>
  );
}
