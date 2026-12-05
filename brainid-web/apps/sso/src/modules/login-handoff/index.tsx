import { useState } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { isAllowedRedirectUri, type BrainIdCongressAudience } from '@brainid/authentication';
import { Button, toast } from '@brainid/share-ui';
import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { useSession } from '../../context/session';
import { StatusLayout } from '../../components/status-layout';
import { i18n, useI18n } from '../../i18n';
import { describeError, errorStatus } from '../../utils/errors';
import { redirectWithCongress } from '../../utils/handoff';
import { allowedRedirectOrigins } from '../../utils/redirect';

const handoffRouteApi = getRouteApi('/login/handoff');

export function LoginHandoffPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const { session } = useSession();
  const { target = '', reason, audience } = handoffRouteApi.useSearch();
  const [retrying, setRetrying] = useState(false);
  const forbidden = reason === 'forbidden';
  const congressAudience: BrainIdCongressAudience = audience === 'PORTAL' ? 'PORTAL' : 'MANAGEMENT';
  const trustedTarget =
    target !== '' && isAllowedRedirectUri(target, allowedRedirectOrigins(), window.location.origin);

  function rejectUntrustedTarget() {
    navigate({
      to: '/error',
      search: {
        code: '400',
        message: i18n.t('login.untrustedRedirect'),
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

  return (
    <StatusLayout>
      <div className="flex flex-col items-center gap-3 text-center">
        <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
          <CircleAlertIcon className="size-6" />
        </span>
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('login.handoffTitle')}</h1>
          <p className="text-sm text-muted-foreground">
            {forbidden ? t('login.handoffForbidden') : t('login.handoffFailed')}
          </p>
        </div>
        <div className="mt-2 flex flex-col gap-2 sm:flex-row">
          {!forbidden ? (
            <Button
              type="button"
              className="bg-brand px-6 text-brand-foreground hover:bg-brand/90"
              disabled={retrying}
              onClick={() => void retry()}
            >
              {retrying ? <Loader2Icon className="size-4 animate-spin" /> : null}
              {t('login.handoffRetry')}
            </Button>
          ) : null}
          <Button type="button" variant={forbidden ? 'default' : 'outline'} onClick={backToLogin}>
            {t('login.handoffBack')}
          </Button>
        </div>
      </div>
    </StatusLayout>
  );
}
