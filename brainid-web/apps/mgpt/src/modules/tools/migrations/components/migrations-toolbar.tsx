import { PlusIcon, RefreshCwIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type MigrationsHeaderProps = {
  onRefresh(): void;
  onCreate(): void;
};

export function MigrationsHeader({ onRefresh, onCreate }: MigrationsHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('migrations.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('migrations.refresh')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('migrations.create')}
        </Button>
      </div>
    </header>
  );
}
