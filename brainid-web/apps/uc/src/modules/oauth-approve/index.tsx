import { useEffect, useState } from 'react';

import { getRouteApi } from '@tanstack/react-router';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Checkbox,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import { describeError } from '../../utils/errors';
import { ssoApiBaseUrl } from '../../utils/sso';
import { ucApi, type OauthApproval } from '../../utils/uc-api';

const approvalRouteApi = getRouteApi('/oauth2/approve');
const API_PREFIX = '/apis/brainid.tolim.cn/v1alpha1';
const APPROVAL_ENDPOINT = `${API_PREFIX}/authz/oauth/v20/authorize/approval`;

type MessageEnvelope = { code: number; message?: string; data?: string };

export function OauthApprovePage() {
  const { t } = useI18n();
  const { oauth_approval: oauthApproval } = approvalRouteApi.useSearch();
  const [approval, setApproval] = useState<OauthApproval | null>(null);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!oauthApproval) {
      return;
    }
    void (async () => {
      try {
        const data = await ucApi.approval(oauthApproval);
        setApproval(data);
        setSelected(new Set(data.scopes));
      } catch (error) {
        toast.error(describeError(error, t('approval.invalid')), {
          id: 'approval-load',
          duration: 8000
        });
      }
    })();
  }, [oauthApproval, t]);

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

  async function submit(approved: boolean) {
    if (!oauthApproval || busy) {
      return;
    }
    setBusy(true);
    try {
      const params: Record<string, string> = {
        user_oauth_approval: String(approved)
      };
      if (approved) {
        for (const scope of selected) {
          params[`scope.${scope}`] = 'true';
        }
      }
      const response = await authClient.http.post<MessageEnvelope>(
        `${ssoApiBaseUrl()}${APPROVAL_ENDPOINT}`,
        null,
        { params, withCredentials: true }
      );
      const redirect = response.data?.data;
      if (response.data?.code === 0 && redirect) {
        window.location.assign(redirect);
        return;
      }
      throw new Error(response.data?.message || 'Approval was rejected');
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
          <CardTitle>{t('approval.title')}</CardTitle>
          <CardDescription>{t('approval.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-5">
          {!approval ? (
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
                      <label htmlFor={`scope-${scope}`} className="font-mono text-sm">
                        {scope}
                      </label>
                    </li>
                  ))}
                </ul>
              </section>
              <div className="flex gap-3">
                <Button type="button" disabled={busy} onClick={() => void submit(true)}>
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