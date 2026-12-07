import { PlusIcon, RefreshCwIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type ApplicationsToolbarProps = {
  initializing: boolean;
  onRefresh(): void;
  onCreate(): void;
};

export function ApplicationsToolbar({
  initializing,
  onRefresh,
  onCreate
}: ApplicationsToolbarProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('applications.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('applications.refresh')}
        </Button>
        <Button type="button" size="sm" disabled={initializing} onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('applications.create')}
        </Button>
      </div>
    </header>
  );
}
