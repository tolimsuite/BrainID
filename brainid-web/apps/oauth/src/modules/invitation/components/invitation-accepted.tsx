import type { AcceptedAccount } from '@brainid/authentication';
import { Button } from '@brainid/share-ui';
import { CircleCheckIcon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';

type InvitationAcceptedProps = {
  account: AcceptedAccount;
  onGoToSignIn: () => void;
};

export function InvitationAccepted({ account, onGoToSignIn }: InvitationAcceptedProps) {
  const { t } = useI18n();

  return (
    <OAuthShell>
      <div className="space-y-6">
        <AuthPageHeader
          tone="success"
          icon={<CircleCheckIcon className="size-6" />}
          title={t('invitation.successTitle')}
          description={t('invitation.successHint')}
        />
        {account.username || account.email ? (
          <div className="rounded-lg bg-muted px-3 py-2 text-center text-sm">
            {account.username || account.email}
          </div>
        ) : null}
        <Button type="button" variant="brand" className="w-full" onClick={onGoToSignIn}>
          {t('invitation.goToSignIn')}
        </Button>
      </div>
    </OAuthShell>
  );
}
