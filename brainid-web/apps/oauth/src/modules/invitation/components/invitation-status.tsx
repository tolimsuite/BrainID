import { Button, Skeleton } from '@brainid/share-ui';
import { CircleXIcon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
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
        <AuthPageHeader
          tone="danger"
          icon={<CircleXIcon className="size-6" />}
          title={t('invitation.invalidTitle')}
          description={t('invitation.invalid')}
        />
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
        <AuthPageHeader
          tone="danger"
          icon={<CircleXIcon className="size-6" />}
          title={t('invitation.invalidTitle')}
          description={message}
        />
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
