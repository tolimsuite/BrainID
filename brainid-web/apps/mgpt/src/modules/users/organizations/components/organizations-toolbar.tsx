import { PlusIcon, RefreshCwIcon, SearchIcon } from 'lucide-react';

import { Button, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type OrganizationsHeaderProps = {
  onRefresh(): void;
  onCreate(): void;
};

export function OrganizationsHeader({ onRefresh, onCreate }: OrganizationsHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('organizations.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('organizations.refresh')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('organizations.create')}
        </Button>
      </div>
    </header>
  );
}

type OrganizationsFilterBarProps = {
  searchInput: string;
  onSearchInputChange(value: string): void;
  onSearch(): void;
};

export function OrganizationsFilterBar({
  searchInput,
  onSearchInputChange,
  onSearch
}: OrganizationsFilterBarProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-center gap-2 border-b p-3">
      <form
        onSubmit={(event) => {
          event.preventDefault();
          onSearch();
        }}
        className="flex flex-1 items-center gap-2"
      >
        <Input
          value={searchInput}
          onChange={(event) => onSearchInputChange(event.target.value)}
          placeholder={t('organizations.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('organizations.search')}
        </Button>
      </form>
    </div>
  );
}
