import type { DeviceApproval } from '@brainid/authentication';
import { Badge, Button } from '@brainid/share-ui';
import { Loader2Icon } from 'lucide-react';

import { useI18n } from '../../../i18n';
import { formatUserCode } from '../../../utils/device';

type ApprovalCardProps = {
  userCode: string;
  approval: DeviceApproval;
  account: string;
  submitting: 'approve' | 'deny' | null;
  onApprove: () => void;
  onDeny: () => void;
  onBackToSignIn: () => void;
};

export function ApprovalCard({
  userCode,
  approval,
  account,
  submitting,
  onApprove,
  onDeny,
  onBackToSignIn
}: ApprovalCardProps) {
  const { t } = useI18n();
  const scopes = approval.scopes ?? [];

  return (
    <>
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
        <Button type="button" variant="brand" disabled={submitting !== null} onClick={onApprove}>
          {submitting === 'approve' ? (
            <Loader2Icon className="size-4 animate-spin" aria-hidden />
          ) : null}
          {t(submitting === 'approve' ? 'device.approving' : 'device.approve')}
        </Button>
        <Button type="button" variant="outline" disabled={submitting !== null} onClick={onDeny}>
          {submitting === 'deny' ? (
            <Loader2Icon className="size-4 animate-spin" aria-hidden />
          ) : null}
          {t(submitting === 'deny' ? 'device.denying' : 'device.deny')}
        </Button>
      </div>

      <Button type="button" variant="ghost" className="w-full" onClick={onBackToSignIn}>
        {t('device.backToSignIn')}
      </Button>
    </>
  );
}
