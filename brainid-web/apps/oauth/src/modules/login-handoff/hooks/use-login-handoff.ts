import { useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { isAllowedRedirectUri, type BrainIdCongressAudience } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { useSession } from '../../../context/session';
import { useI18n } from '../../../i18n';
import { describeError, errorStatus } from '../../../utils/errors';
import { redirectWithCongress } from '../../../utils/handoff';
import { allowedRedirectOrigins } from '../../../utils/redirect';

type UseLoginHandoffOptions = {
  target: string;
  reason: string | undefined;
  audience: string | undefined;
};

export function useLoginHandoff({ target, reason, audience }: UseLoginHandoffOptions) {
  const { t } = useI18n();
  const navigate = useNavigate();
  const { session } = useSession();
  const [retrying, setRetrying] = useState(false);
  const forbidden = reason === 'forbidden';
  const congressAudience: BrainIdCongressAudience = audience === 'UC' ? 'UC' : 'MANAGEMENT';
  const trustedTarget =
    target !== '' && isAllowedRedirectUri(target, allowedRedirectOrigins(), window.location.origin);

  function rejectUntrustedTarget() {
    navigate({
      to: '/error',
      search: {
        code: '400',
        message: t('login.untrustedRedirect'),
        reason: 'untrustedRedirect'
      },
      replace: true
    });
  }

  async function retry() {
    if (!target) {
      navigate({ to: '/login', replace: true });
      return;
    }
    if (!trustedTarget) {
      rejectUntrustedTarget();
      return;
    }
    if (!session) {
      navigate({
        to: '/login',
        search: { redirect_uri: target, handoff: 'congress', audience: congressAudience },
        replace: true
      });
      return;
    }
    setRetrying(true);
    try {
      await redirectWithCongress(target, congressAudience);
    } catch (error) {
      setRetrying(false);
      toast.error(
        errorStatus(error) === 403
          ? t('login.handoffForbidden')
          : describeError(error, t('login.handoffFailed')),
        { id: 'login-handoff', duration: 8000 }
      );
    }
  }

  function backToLogin() {
    if (trustedTarget) {
      navigate({
        to: '/login',
        search: { redirect_uri: target, handoff: 'congress', audience: congressAudience },
        replace: true
      });
      return;
    }
    navigate({ to: '/login', replace: true });
  }

  return { forbidden, retrying, retry, backToLogin };
}
