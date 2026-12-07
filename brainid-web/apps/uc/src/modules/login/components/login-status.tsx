import { Loader2Icon } from 'lucide-react';

import { StatusIcon } from '../../../components/status-icon';
import { useI18n } from '../../../i18n';

type LoginStatusProps = {
  oauthLoginUrl: string | null;
};

export function LoginStatus({ oauthLoginUrl }: LoginStatusProps) {
  const { t } = useI18n();

  if (!oauthLoginUrl) {
    return <p className="max-w-sm text-sm text-destructive">{t('login.missing')}</p>;
  }

  return (
    <>
      <StatusIcon tone="muted">
        <Loader2Icon className="size-6 animate-spin" />
      </StatusIcon>
      <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
        {t('login.redirecting')}
      </p>
    </>
  );
}
