import { Button, Skeleton } from '@brainid/share-ui';
import { CircleXIcon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';
import { DeviceHeader } from './device-header';

export function DeviceChecking() {
  const { t } = useI18n();

  return (
    <OAuthShell>
      <div className="space-y-6">
        <DeviceHeader />
        <p className="text-center text-sm text-muted-foreground">{t('device.checking')}</p>
        <Skeleton className="h-20 w-full" />
        <Skeleton className="h-9 w-full" />
        <Skeleton className="h-9 w-full" />
      </div>
    </OAuthShell>
  );
}

type DeviceLoadErrorProps = {
  message: string;
  onRetry: () => void;
  onUseAnotherCode: () => void;
  onBackToSignIn: () => void;
};

export function DeviceLoadError({
  message,
  onRetry,
  onUseAnotherCode,
  onBackToSignIn
}: DeviceLoadErrorProps) {
  const { t } = useI18n();

  return (
    <OAuthShell>
      <div className="space-y-6">
        <AuthPageHeader
          tone="danger"
          icon={<CircleXIcon className="size-6" />}
          title={t('device.title')}
          description={message}
        />
        <div className="space-y-2">
          <Button type="button" variant="brand" className="w-full" onClick={onRetry}>
            {t('common.retry')}
          </Button>
          <Button type="button" variant="outline" className="w-full" onClick={onUseAnotherCode}>
            {t('device.useAnotherCode')}
          </Button>
          <Button type="button" variant="ghost" className="w-full" onClick={onBackToSignIn}>
            {t('device.backToSignIn')}
          </Button>
        </div>
      </div>
    </OAuthShell>
  );
}
