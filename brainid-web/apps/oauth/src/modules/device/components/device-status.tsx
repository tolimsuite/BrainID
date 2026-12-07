import { Button, Skeleton } from '@brainid/share-ui';
import { CircleXIcon } from 'lucide-react';

import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';
import { DeviceHeader } from './device-header';
import { TONE_CLASS } from '../model';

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
        <div className="flex flex-col items-center gap-3 text-center">
          <span className={`grid size-12 place-items-center rounded-full ${TONE_CLASS.danger}`}>
            <CircleXIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('device.title')}</h1>
            <p className="text-sm text-muted-foreground">{message}</p>
          </div>
        </div>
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
