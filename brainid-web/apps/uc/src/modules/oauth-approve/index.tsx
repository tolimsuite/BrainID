import { getRouteApi } from '@tanstack/react-router';

import { Card, CardContent, CardDescription, CardHeader, Skeleton } from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { ApprovalDetails } from './components/approval-details';
import { ApprovalLoadError, ApprovalMissing } from './components/approval-notices';
import { useOauthApproval } from './hooks/use-oauth-approval';

const approvalRouteApi = getRouteApi('/oauth2/approve');

export function OauthApprovePage() {
  const { t } = useI18n();
  const { oauth_approval: oauthApproval } = approvalRouteApi.useSearch();
  const { approval, selected, busy, loadFailed, toggle, submit, retry } =
    useOauthApproval(oauthApproval);

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('approval.title')}</h1>
          <CardDescription>{t('approval.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-5">
          {!oauthApproval ? (
            <ApprovalMissing />
          ) : loadFailed ? (
            <ApprovalLoadError onRetry={retry} />
          ) : !approval ? (
            <Skeleton className="h-24 w-full" />
          ) : (
            <ApprovalDetails
              approval={approval}
              selected={selected}
              busy={busy}
              onToggle={toggle}
              onApprove={() => void submit(true)}
              onDeny={() => void submit(false)}
            />
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}
