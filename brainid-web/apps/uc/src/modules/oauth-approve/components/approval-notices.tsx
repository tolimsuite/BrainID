import { useEffect } from 'react';

import { Button, toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

export function ApprovalMissing() {
  const { t } = useI18n();

  useEffect(() => {
    toast.error(t('approval.missingRequest'), { id: 'approval-missing', duration: 8000 });
  }, []);

  return (
    <div role="alert" className="space-y-3 text-sm text-muted-foreground">
      <p>{t('approval.missingRequest')}</p>
      <Button type="button" variant="outline" size="sm" onClick={() => window.location.assign('/')}>
        {t('error.back')}
      </Button>
    </div>
  );
}

type ApprovalLoadErrorProps = {
  onRetry: () => void;
};

export function ApprovalLoadError({ onRetry }: ApprovalLoadErrorProps) {
  const { t } = useI18n();

  return (
    <div
      role="alert"
      className="flex flex-col items-start gap-3 text-sm text-muted-foreground sm:flex-row sm:items-center sm:justify-between"
    >
      <span>{t('approval.loadFailed')}</span>
      <Button type="button" variant="outline" size="sm" onClick={onRetry}>
        {t('common.retry')}
      </Button>
    </div>
  );
}
