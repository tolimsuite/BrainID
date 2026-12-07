import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

type OverviewLoadErrorProps = {
  message: string;
  onRetry: () => void;
};

export function OverviewLoadError({ message, onRetry }: OverviewLoadErrorProps) {
  const { t } = useI18n();

  return (
    <div
      role="alert"
      className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
    >
      <span>{message}</span>
      <Button type="button" variant="outline" size="sm" onClick={onRetry}>
        {t('common.retry')}
      </Button>
    </div>
  );
}
