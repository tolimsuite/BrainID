import { PlusIcon, RefreshCwIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type SiemToolbarProps = {
  onRefresh(): void;
  onCreate(): void;
};

export function SiemToolbar({ onRefresh, onCreate }: SiemToolbarProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('siem.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('siem.refresh')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('siem.create')}
        </Button>
      </div>
    </header>
  );
}
