import { KeyRoundIcon } from 'lucide-react';

import { Button, Card, StatusBadge, Textarea } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { WebhookTokenState } from '../../../../services/sync-admin';

interface WebhookTokenTabProps {
  state: WebhookTokenState | null;
  rotatedToken: string;
  onRotate: () => void;
}

export function WebhookTokenTab({ state, rotatedToken, onRotate }: WebhookTokenTabProps) {
  const { t } = useI18n();

  return (
    <Card className="p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <p className="text-sm font-medium">{t('syncAdmin.webhook.title')}</p>
          <p className="text-xs text-muted-foreground">{t('syncAdmin.webhook.description')}</p>
        </div>
        <Button type="button" variant="outline" size="sm" onClick={() => onRotate()}>
          <KeyRoundIcon className="size-3.5" />
          {t('syncAdmin.webhook.rotate')}
        </Button>
      </div>
      <div className="mt-3 flex items-center gap-2">
        <StatusBadge tone={state?.configured ? 'success' : 'neutral'}>
          {state?.configured
            ? t('syncAdmin.webhook.configured')
            : t('syncAdmin.webhook.notConfigured')}
        </StatusBadge>
        {state?.tokenMask ? (
          <span className="font-mono text-xs text-muted-foreground">{state.tokenMask}</span>
        ) : null}
      </div>
      {rotatedToken ? (
        <Textarea readOnly rows={2} className="mt-3 font-mono text-xs" value={rotatedToken} />
      ) : null}
    </Card>
  );
}
