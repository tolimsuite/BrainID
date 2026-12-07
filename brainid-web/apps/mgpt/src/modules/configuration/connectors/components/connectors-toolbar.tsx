import { useMemo } from 'react';

import { PlusIcon, RefreshCwIcon, SearchIcon } from 'lucide-react';

import {
  Button,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { STATUS_ACTIVE, STATUS_ALL, STATUS_DISABLED } from '../model';

type ConnectorsHeaderProps = {
  onRefresh(): void;
  onCreate(): void;
};

export function ConnectorsHeader({ onRefresh, onCreate }: ConnectorsHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('connectors.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('connectors.refresh')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('connectors.create')}
        </Button>
      </div>
    </header>
  );
}

type ConnectorsFilterBarProps = {
  searchInput: string;
  statusFilter: string;
  onSearchInputChange(value: string): void;
  onSearch(): void;
  onStatusFilterChange(value: string): void;
};

export function ConnectorsFilterBar({
  searchInput,
  statusFilter,
  onSearchInputChange,
  onSearch,
  onStatusFilterChange
}: ConnectorsFilterBarProps) {
  const { t } = useI18n();
  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('connectors.status.all') },
      { value: STATUS_ACTIVE, label: t('connectors.status.active') },
      { value: STATUS_DISABLED, label: t('connectors.status.disabled') }
    ],
    [t]
  );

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
          placeholder={t('connectors.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('connectors.search')}
        </Button>
      </form>
      <Select
        value={statusFilter}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onStatusFilterChange(String(value));
        }}
        items={statusItems}
      >
        <SelectTrigger size="sm" className="w-28">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {statusItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}
