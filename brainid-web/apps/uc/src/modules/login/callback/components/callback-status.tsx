import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { AuthPageHeader } from '../../../../components/auth-page-header';
import { StatusIcon } from '../../../../components/status-icon';
import { useI18n } from '../../../../i18n';

type CallbackStatusProps = {
  failed: boolean;
  reason: string;
  onRetry: () => void;
  onLogout: () => void;
};

export function CallbackStatus({ failed, reason, onRetry, onLogout }: CallbackStatusProps) {
  const { t } = useI18n();

  if (!failed) {
    return (
      <>
        <StatusIcon tone="muted">
          <Loader2Icon className="size-6 animate-spin" />
        </StatusIcon>
        <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
          {t('login.exchanging')}
        </p>
      </>
    );
  }

  return (
    <>
      <AuthPageHeader
        tone="danger"
        icon={<CircleAlertIcon className="size-6" />}
        title={t('error.title')}
        description={reason || t('login.exchangeFailed')}
      />
      <Button type="button" variant="brand" className="mt-2 px-8" onClick={onRetry}>
        {t('login.retry')}
      </Button>
      <Button type="button" variant="ghost" onClick={onLogout}>
        {t('header.logout')}
      </Button>
    </>
  );
}
