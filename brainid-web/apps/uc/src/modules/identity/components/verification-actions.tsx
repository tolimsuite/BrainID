import { RefreshCwIcon, ShieldCheckIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

type VerificationActionsProps = {
  starting: boolean;
  onStart: () => void;
  onRefresh: () => void;
};

export function VerificationActions({ starting, onStart, onRefresh }: VerificationActionsProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap gap-2">
      <Button type="button" variant="brand" disabled={starting} onClick={onStart}>
        <ShieldCheckIcon className="size-4" aria-hidden />
        {starting ? t('identity.starting') : t('identity.start')}
      </Button>
      <Button type="button" variant="outline" onClick={onRefresh}>
        <RefreshCwIcon className="size-4" aria-hidden />
        {t('identity.refresh')}
      </Button>
    </div>
  );
}
