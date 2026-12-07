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

type Option = { value: string; label: string };

type SynchronizersHeaderProps = {
  onRefresh(): void;
  onCreate(): void;
};

export function SynchronizersHeader({ onRefresh, onCreate }: SynchronizersHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('synchronizers.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('synchronizers.refresh')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('synchronizers.create')}
        </Button>
      </div>
    </header>
  );
}

type SynchronizersFilterBarProps = {
  searchInput: string;
  sourceTypeFilter: string;
  statusFilter: string;
  sourceTypeItems: Option[];
  statusItems: Option[];
  onSearchInputChange(value: string): void;
  onSearch(): void;
  onSourceTypeFilterChange(value: string): void;
  onStatusFilterChange(value: string): void;
};

export function SynchronizersFilterBar({
  searchInput,
  sourceTypeFilter,
  statusFilter,
  sourceTypeItems,
  statusItems,
  onSearchInputChange,
  onSearch,
  onSourceTypeFilterChange,
  onStatusFilterChange
}: SynchronizersFilterBarProps) {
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
          placeholder={t('synchronizers.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('synchronizers.search')}
        </Button>
      </form>
      <Select
        value={sourceTypeFilter}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onSourceTypeFilterChange(String(value));
        }}
        items={sourceTypeItems}
      >
        <SelectTrigger size="sm" className="w-40">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {sourceTypeItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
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
