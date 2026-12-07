import { Button, Skeleton } from '@brainid/share-ui';
import { CircleXIcon } from 'lucide-react';

import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';
import { InvitationHeader } from './invitation-header';

export function InvitationLoading() {
  return (
    <OAuthShell>
      <div className="space-y-6">
        <InvitationHeader />
        <Skeleton className="h-16 w-full" />
        <Skeleton className="h-9 w-full" />
        <Skeleton className="h-9 w-full" />
        <Skeleton className="h-9 w-full" />
      </div>
    </OAuthShell>
  );
}

export function InvitationInvalid({ onBackToSignIn }: { onBackToSignIn: () => void }) {
  const { t } = useI18n();

  return (
    <OAuthShell>
      <div className="space-y-6">
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleXIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('invitation.invalidTitle')}</h1>
            <p className="text-sm text-muted-foreground">{t('invitation.invalid')}</p>
          </div>
        </div>
        <Button type="button" variant="brand" className="w-full" onClick={onBackToSignIn}>
          {t('invitation.backToSignIn')}
        </Button>
      </div>
    </OAuthShell>
  );
}

type InvitationLoadErrorProps = {
  message: string;
  onRetry: () => void;
  onBackToSignIn: () => void;
};

export function InvitationLoadError({
  message,
  onRetry,
  onBackToSignIn
}: InvitationLoadErrorProps) {
  const { t } = useI18n();

  return (
    <OAuthShell>
      <div className="space-y-6">
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleXIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('invitation.invalidTitle')}</h1>
            <p className="text-sm text-muted-foreground">{message}</p>
          </div>
        </div>
        <div className="space-y-2">
          <Button type="button" variant="brand" className="w-full" onClick={onRetry}>
            {t('common.retry')}
          </Button>
          <Button type="button" variant="ghost" className="w-full" onClick={onBackToSignIn}>
            {t('invitation.backToSignIn')}
          </Button>
        </div>
      </div>
    </OAuthShell>
  );
}
