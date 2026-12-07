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
import {
  PROVIDER_ALL,
  PROVIDER_OPTIONS,
  STATUS_ACTIVE,
  STATUS_ALL,
  STATUS_DISABLED
} from '../model';

type SocialServicesHeaderProps = {
  onRefresh(): void;
  onCreate(): void;
};

export function SocialServicesHeader({ onRefresh, onCreate }: SocialServicesHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('socialServices.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('socialServices.refresh')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('socialServices.create')}
        </Button>
      </div>
    </header>
  );
}

type SocialServicesFilterBarProps = {
  searchInput: string;
  providerFilter: string;
  statusFilter: string;
  onSearchInputChange(value: string): void;
  onSearch(): void;
  onProviderFilterChange(value: string): void;
  onStatusFilterChange(value: string): void;
};

export function SocialServicesFilterBar({
  searchInput,
  providerFilter,
  statusFilter,
  onSearchInputChange,
  onSearch,
  onProviderFilterChange,
  onStatusFilterChange
}: SocialServicesFilterBarProps) {
  const { t } = useI18n();

  const providerItems = useMemo(
    () => [
      { value: PROVIDER_ALL, label: t('socialServices.providers.all') },
      ...PROVIDER_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) }))
    ],
    [t]
  );

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('socialServices.status.all') },
      { value: String(STATUS_ACTIVE), label: t('socialServices.status.active') },
      { value: String(STATUS_DISABLED), label: t('socialServices.status.disabled') }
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
          placeholder={t('socialServices.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('socialServices.search')}
        </Button>
      </form>
      <Select
        value={providerFilter}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onProviderFilterChange(String(value));
        }}
        items={providerItems}
      >
        <SelectTrigger size="sm" className="w-36">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {providerItems.map((item) => (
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
