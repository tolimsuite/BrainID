import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';

import { useNavigate, useRouterState } from '@tanstack/react-router';

import type { BrainIdSession, DeviceApproval } from '@brainid/authentication';
import {
  Badge,
  Button,
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input,
  Skeleton,
  toast
} from '@brainid/share-ui';
import { CircleCheckIcon, CircleXIcon, Loader2Icon, MonitorSmartphoneIcon } from 'lucide-react';

import { OAuthShell } from '../../components/oauth-shell';
import { i18n, useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import {
  deviceApprovalUrl,
  formatUserCode,
  isCompleteUserCode,
  normalizeUserCode,
  readDeviceUserCode
} from '../../utils/device';
import { describeError, errorStatus, localizeError } from '../../utils/errors';

type DecisionChoice = 'APPROVED' | 'DENIED';

function resultCopy(
  status: string,
  t: (key: string) => string
): { title: string; hint: string; tone: 'success' | 'danger' | 'muted' } {
  switch (status) {
    case 'APPROVED':
      return {
        title: t('device.resultApprovedTitle'),
        hint: t('device.resultApprovedHint'),
        tone: 'success'
      };
    case 'DENIED':
      return {
        title: t('device.resultDeniedTitle'),
        hint: t('device.resultDeniedHint'),
        tone: 'danger'
      };
    case 'EXPIRED':
      return {
        title: t('device.resultExpiredTitle'),
        hint: t('device.resultExpiredHint'),
        tone: 'danger'
      };
    default:
      return {
        title: t('device.resultConsumedTitle'),
        hint: t('device.resultConsumedHint'),
        tone: 'muted'
      };
  }
}

const TONE_CLASS: Record<'success' | 'danger' | 'muted', string> = {
  success: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400',
  danger: 'bg-destructive/10 text-destructive',
  muted: 'bg-muted text-muted-foreground'
};

export function DevicePage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const searchStr = useRouterState({ select: (state) => state.location.searchStr });
  const userCode = useMemo(() => readDeviceUserCode(searchStr), [searchStr]);

  const [enteredCode, setEnteredCode] = useState('');
  const [codeError, setCodeError] = useState('');
  const [checking, setChecking] = useState(false);
  const [approval, setApproval] = useState<DeviceApproval | null>(null);
  const [account, setAccount] = useState('');
  const [loadError, setLoadError] = useState('');
  const [submitting, setSubmitting] = useState<'approve' | 'deny' | null>(null);
  const [decision, setDecision] = useState<DecisionChoice | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);

  const goToLogin = useCallback(() => {
    navigate({
      to: '/login',
      search: { redirect_uri: deviceApprovalUrl(window.location.origin, userCode) },
      replace: true
    });
  }, [navigate, userCode]);

  const backToSignIn = useCallback(() => {
    navigate({ to: '/login', replace: true });
  }, [navigate]);

  const useAnotherCode = useCallback(() => {
    navigate({ to: '/device', replace: true });
  }, [navigate]);

  useEffect(() => {
    if (!userCode) {
      return undefined;
    }
    let cancelled = false;
    setChecking(true);
    setLoadError('');
    setApproval(null);
    setDecision(null);

    void (async () => {
      let session: BrainIdSession | null;
      try {
        session = await authClient.currentSession();
      } catch {
        session = null;
      }
      if (cancelled) {
        return;
      }
      if (!session || (session.twoFactor ?? 0) > 0) {
        goToLogin();
        return;
      }
      setAccount(session.user.displayName || session.user.username || '');
      try {
        const result = await authClient.deviceApproval(userCode);
        if (!cancelled) {
          setApproval(result);
        }
      } catch (error) {
        if (cancelled) {
          return;
        }
        if (errorStatus(error) === 401) {
          goToLogin();
          return;
        }
        const message = localizeError(error, i18n.t('device.loadFailed'), (key) => i18n.t(key));
        setLoadError(message);
        toast.error(message, { id: 'device-error', duration: 8000 });
      } finally {
        if (!cancelled) {
          setChecking(false);
        }
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [goToLogin, reloadNonce, userCode]);

  function handleCodeSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const code = normalizeUserCode(enteredCode);
    if (!isCompleteUserCode(code)) {
      setCodeError(t('device.codeIncomplete'));
      return;
    }
    setCodeError('');
    navigate({ to: '/device', search: { user_code: code }, replace: true });
  }

  async function submitDecision(approve: boolean) {
    if (submitting) {
      return;
    }
    setSubmitting(approve ? 'approve' : 'deny');
    try {
      await authClient.decideDevice(userCode, approve);
      setDecision(approve ? 'APPROVED' : 'DENIED');
      toast.success(t(approve ? 'device.resultApprovedTitle' : 'device.resultDeniedTitle'), {
        id: 'device-decision'
      });
    } catch (error) {
      toast.error(describeError(error, t('device.failed')), {
        id: 'device-error',
        duration: 8000
      });
    } finally {
      setSubmitting(null);
    }
  }

  function renderHeader() {
    return (
      <div className="flex flex-col items-center gap-3 text-center">
        <span className="grid size-12 place-items-center rounded-2xl bg-brand-soft text-brand">
          <MonitorSmartphoneIcon className="size-6" />
        </span>
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('device.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('device.subtitle')}</p>
        </div>
      </div>
    );
  }

  if (!userCode) {
    return (
      <OAuthShell>
        <div className="space-y-6">
          {renderHeader()}
          <form noValidate onSubmit={handleCodeSubmit}>
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor="device-code">{t('device.codeLabel')}</FieldLabel>
                <Input
                  id="device-code"
                  name="device-code"
                  autoComplete="off"
                  autoFocus
                  className="text-center font-mono text-base tracking-[0.3em]"
                  placeholder={t('device.codePlaceholder')}
                  value={enteredCode}
                  onChange={(event) => {
                    setEnteredCode(normalizeUserCode(event.target.value));
                    setCodeError('');
                  }}
                  aria-invalid={codeError ? true : undefined}
                  aria-describedby={codeError ? 'device-code-error' : undefined}
                  required
                />
                {codeError ? <FieldError id="device-code-error">{codeError}</FieldError> : null}
              </Field>
              <Field>
                <Button type="submit" variant="brand" className="w-full">
                  {t('device.codeContinue')}
                </Button>
              </Field>
            </FieldGroup>
          </form>
          <Button type="button" variant="ghost" className="w-full" onClick={backToSignIn}>
            {t('device.backToSignIn')}
          </Button>
        </div>
      </OAuthShell>
    );
  }

  if (checking) {
    return (
      <OAuthShell>
        <div className="space-y-6">
          {renderHeader()}
          <p className="text-center text-sm text-muted-foreground">{t('device.checking')}</p>
          <Skeleton className="h-20 w-full" />
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
        </div>
      </OAuthShell>
    );
  }

  if (loadError) {
    return (
      <OAuthShell>
        <div className="space-y-6">
          <div className="flex flex-col items-center gap-3 text-center">
            <span className={`grid size-12 place-items-center rounded-full ${TONE_CLASS.danger}`}>
              <CircleXIcon className="size-6" />
            </span>
            <div className="space-y-1">
              <h1 className="text-xl font-semibold">{t('device.title')}</h1>
              <p className="text-sm text-muted-foreground">{loadError}</p>
            </div>
          </div>
          <div className="space-y-2">
            <Button
              type="button"
              variant="brand"
              className="w-full"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              {t('common.retry')}
            </Button>
            <Button type="button" variant="outline" className="w-full" onClick={useAnotherCode}>
              {t('device.useAnotherCode')}
            </Button>
            <Button type="button" variant="ghost" className="w-full" onClick={backToSignIn}>
              {t('device.backToSignIn')}
            </Button>
          </div>
        </div>
      </OAuthShell>
    );
  }

  if (!approval) {
    return null;
  }

  const status = decision ?? (approval.status ? approval.status.toUpperCase() : 'PENDING');
  const scopes = approval.scopes ?? [];

  if (status !== 'PENDING') {
    const copy = resultCopy(status, t);
    return (
      <OAuthShell>
        <div className="space-y-6">
          <div className="flex flex-col items-center gap-3 text-center">
            <span
              className={`grid size-12 place-items-center rounded-full ${TONE_CLASS[copy.tone]}`}
            >
              {copy.tone === 'success' ? (
                <CircleCheckIcon className="size-6" />
              ) : copy.tone === 'danger' ? (
                <CircleXIcon className="size-6" />
              ) : (
                <CircleCheckIcon className="size-6" />
              )}
            </span>
            <div className="space-y-1">
              <h1 className="text-xl font-semibold">{copy.title}</h1>
              <p className="text-sm text-muted-foreground">{copy.hint}</p>
            </div>
          </div>
          <div className="space-y-2">
            <Button type="button" variant="brand" className="w-full" onClick={backToSignIn}>
              {t('device.backToSignIn')}
            </Button>
            <Button type="button" variant="outline" className="w-full" onClick={useAnotherCode}>
              {t('device.useAnotherCode')}
            </Button>
          </div>
        </div>
      </OAuthShell>
    );
  }

  return (
    <OAuthShell>
      <div className="space-y-6">
        {renderHeader()}

        <div className="rounded-lg bg-muted px-3 py-2 text-center">
          <p className="text-xs text-muted-foreground">{t('device.codeLabel')}</p>
          <p className="font-mono text-lg font-semibold tracking-[0.2em]">
            {formatUserCode(userCode)}
          </p>
        </div>

        <div className="space-y-3 rounded-lg border px-4 py-3 text-sm">
          <div className="flex items-center justify-between gap-3">
            <span className="text-muted-foreground">{t('device.clientLabel')}</span>
            <span className="min-w-0 truncate font-medium">
              {approval.clientName || approval.clientId || '—'}
            </span>
          </div>
          {account ? (
            <div className="flex items-center justify-between gap-3">
              <span className="text-muted-foreground">{t('device.accountLabel')}</span>
              <span className="min-w-0 truncate font-medium">{account}</span>
            </div>
          ) : null}
          <div className="space-y-1.5">
            <span className="text-muted-foreground">{t('device.scopesLabel')}</span>
            <div className="flex flex-wrap gap-1.5">
              {scopes.length > 0 ? (
                scopes.map((scope) => (
                  <Badge key={scope} variant="secondary">
                    {scope}
                  </Badge>
                ))
              ) : (
                <span className="text-muted-foreground">{t('device.noScopes')}</span>
              )}
            </div>
          </div>
        </div>

        <p className="text-center text-xs text-muted-foreground">{t('device.pendingHint')}</p>

        <div className="grid gap-2 sm:grid-cols-2">
          <Button
            type="button"
            variant="brand"
            disabled={submitting !== null}
            onClick={() => void submitDecision(true)}
          >
            {submitting === 'approve' ? <Loader2Icon className="size-4 animate-spin" /> : null}
            {t(submitting === 'approve' ? 'device.approving' : 'device.approve')}
          </Button>
          <Button
            type="button"
            variant="outline"
            disabled={submitting !== null}
            onClick={() => void submitDecision(false)}
          >
            {submitting === 'deny' ? <Loader2Icon className="size-4 animate-spin" /> : null}
            {t(submitting === 'deny' ? 'device.denying' : 'device.deny')}
          </Button>
        </div>

        <Button type="button" variant="ghost" className="w-full" onClick={backToSignIn}>
          {t('device.backToSignIn')}
        </Button>
      </div>
    </OAuthShell>
  );
}
