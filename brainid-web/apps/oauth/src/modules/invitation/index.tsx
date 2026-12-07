import { useMemo, useState } from 'react';

import { useNavigate, useRouterState } from '@tanstack/react-router';

import type { AcceptedAccount } from '@brainid/authentication';
import { Button } from '@brainid/share-ui';

import { OAuthShell } from '../../components/oauth-shell';
import { useI18n } from '../../i18n';
import { readInvitationToken } from '../../utils/invitation';
import { InvitationAccepted } from './components/invitation-accepted';
import { InvitationForm } from './components/invitation-form';
import { InvitationHeader } from './components/invitation-header';
import {
  InvitationLoadError,
  InvitationInvalid,
  InvitationLoading
} from './components/invitation-status';
import { InvitationSummary } from './components/invitation-summary';
import { formatExpiry } from './model';
import { useInvitation } from './hooks/use-invitation';

export function InvitationPage() {
  const { t, locale } = useI18n();
  const navigate = useNavigate();
  const searchStr = useRouterState({ select: (state) => state.location.searchStr });
  const token = useMemo(() => readInvitationToken(searchStr), [searchStr]);
  const invitation = useInvitation(token);
  const [accepted, setAccepted] = useState<AcceptedAccount | null>(null);

  function backToSignIn() {
    navigate({ to: '/login', replace: true });
  }

  function goToSignIn() {
    const account = accepted?.username || accepted?.email || '';
    navigate({ to: '/login', search: account ? { account } : {} });
  }

  if (invitation.stage === 'loading') {
    return <InvitationLoading />;
  }

  if (invitation.stage === 'invalid') {
    return <InvitationInvalid onBackToSignIn={backToSignIn} />;
  }

  if (invitation.stage === 'error') {
    return (
      <InvitationLoadError
        message={invitation.loadError}
        onRetry={invitation.retry}
        onBackToSignIn={backToSignIn}
      />
    );
  }

  if (accepted) {
    return <InvitationAccepted account={accepted} onGoToSignIn={goToSignIn} />;
  }

  const expires = formatExpiry(invitation.validation?.expires, locale);

  return (
    <OAuthShell>
      <div className="space-y-6">
        <InvitationHeader />
        <InvitationSummary validation={invitation.validation} expires={expires} />
        <InvitationForm token={token} onAccepted={setAccepted} />
        <Button type="button" variant="ghost" className="w-full" onClick={backToSignIn}>
          {t('invitation.backToSignIn')}
        </Button>
      </div>
    </OAuthShell>
  );
}
