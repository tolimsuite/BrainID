import { useEffect, useState } from 'react';

import { getRouteApi } from '@tanstack/react-router';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Checkbox,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { i18n, useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi, type OauthApproval } from '../../utils/uc-api';

const approvalRouteApi = getRouteApi('/oauth2/approve');

const scopeDescriptions: Record<string, string> = {
  openid: 'approval.scopeOpenid',
  profile: 'approval.scopeProfile',
  email: 'approval.scopeEmail'
};

export function OauthApprovePage() {
  const { t } = useI18n();
  const { oauth_approval: oauthApproval } = approvalRouteApi.useSearch();
  const [approval, setApproval] = useState<OauthApproval | null>(null);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [busy, setBusy] = useState(false);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  useEffect(() => {
    if (!oauthApproval) {
      return;
    }
    setLoadFailed(false);
    void (async () => {
      try {
        const data = await ucApi.approval(oauthApproval);
        setApproval(data);
        setSelected(new Set(data.scopes));
        if (data.approvalPrompt === 'auto') {
          void submit(true, new Set(data.scopes));
        }
      } catch (error) {
        setLoadFailed(true);
        toast.error(describeError(error, i18n.t('approval.loadFailed')), {
          id: 'approval-load',
          duration: 8000
        });
      }
    })();
  }, [loadNonce, oauthApproval]);

  function toggle(scope: string, checked: boolean) {
    setSelected((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(scope);
      } else {
        next.delete(scope);
      }
      return next;
    });
  }

  async function submit(approved: boolean, scopeOverride?: Set<string>) {
    if (!oauthApproval || busy) {
      return;
    }
    setBusy(true);
    try {
      const scopes = [...(scopeOverride ?? selected)];
      const redirect = await ucApi.approve(oauthApproval, approved, scopes);
      if (redirect) {
        window.location.assign(redirect);
        return;
      }
      throw new Error('Approval was rejected');
    } catch (error) {
      toast.error(describeError(error, t('approval.invalid')), {
        id: 'approval-submit',
        duration: 8000
      });
      setBusy(false);
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('approval.title')}</h1>
          <CardDescription>{t('approval.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-5">
          {!oauthApproval ? (
            <div role="alert" className="space-y-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
              <p>{t('approval.missingRequest')}</p>
              <Button type="button" variant="outline" size="sm" onClick={() => window.location.assign('/')}>
                {t('error.back')}
              </Button>
            </div>
          ) : loadFailed ? (
            <div
              role="alert"
              className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
            >
              <span>{t('approval.loadFailed')}</span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setLoadNonce((value) => value + 1)}
              >
                {t('common.retry')}
              </Button>
            </div>
          ) : !approval ? (
            <Skeleton className="h-24 w-full" />
          ) : (
            <>
              <div>
                <p className="text-sm font-medium">{approval.appName}</p>
                <p className="font-mono text-xs text-muted-foreground">
                  {approval.clientId}
                </p>
              </div>
              <section className="space-y-2">
                <h2 className="text-sm font-medium">{t('approval.scopes')}</h2>
                <ul className="space-y-2">
                  {approval.scopes.map((scope) => (
                    <li key={scope} className="flex items-center gap-2">
                      <Checkbox
                        id={`scope-${scope}`}
                        checked={selected.has(scope)}
                        onCheckedChange={(checked) => toggle(scope, checked === true)}
                      />
                      <label htmlFor={`scope-${scope}`} className="text-sm">
                        <span className="font-medium">
                          {scopeDescriptions[scope] ? t(scopeDescriptions[scope]) : scope}
                        </span>
                        <span className="ml-2 font-mono text-xs text-muted-foreground">
                          {scope}
                        </span>
                      </label>
                    </li>
                  ))}
                </ul>
              </section>
              <div className="flex gap-3">
                <Button
                  type="button"
                  variant="brand"
                  disabled={busy}
                  onClick={() => void submit(true)}
                >
                  {t('approval.approve')}
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  disabled={busy}
                  onClick={() => void submit(false)}
                >
                  {t('approval.deny')}
                </Button>
              </div>
            </>
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}