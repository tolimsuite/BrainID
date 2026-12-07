import type { AcceptedAccount } from '@brainid/authentication';
import { Button } from '@brainid/share-ui';
import { CircleCheckIcon } from 'lucide-react';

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
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
            <CircleCheckIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('invitation.successTitle')}</h1>
            <p className="text-sm text-muted-foreground">{t('invitation.successHint')}</p>
          </div>
        </div>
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
