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
import { RESOURCE_TYPES, TYPE_ALL } from '../model';

type Option = { value: string; label: string };

type PermissionsHeaderProps = {
  onRefresh(): void;
  onCreate(): void;
};

export function PermissionsHeader({ onRefresh, onCreate }: PermissionsHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('permissions.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('permissions.refresh')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('permissions.create')}
        </Button>
      </div>
    </header>
  );
}

type PermissionsFilterBarProps = {
  searchInput: string;
  appId: string;
  typeFilter: string;
  appItems: Option[];
  onSearchInputChange(value: string): void;
  onSearch(): void;
  onAppChange(value: string): void;
  onTypeFilterChange(value: string): void;
};

export function PermissionsFilterBar({
  searchInput,
  appId,
  typeFilter,
  appItems,
  onSearchInputChange,
  onSearch,
  onAppChange,
  onTypeFilterChange
}: PermissionsFilterBarProps) {
  const { t } = useI18n();
  const typeItems = useMemo(
    () => [
      { value: TYPE_ALL, label: t('permissions.types.all') },
      ...RESOURCE_TYPES.map((item) => ({ value: item.value, label: t(item.labelKey) }))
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
          placeholder={t('permissions.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('permissions.search')}
        </Button>
      </form>
      <Select
        value={appId}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onAppChange(String(value));
        }}
        items={appItems}
      >
        <SelectTrigger size="sm" className="w-44">
          <SelectValue placeholder={t('permissions.selectApp')} />
        </SelectTrigger>
        <SelectContent>
          {appItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      <Select
        value={typeFilter}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onTypeFilterChange(String(value));
        }}
        items={typeItems}
      >
        <SelectTrigger size="sm" className="w-28">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {typeItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}
