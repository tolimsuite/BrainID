import { DownloadIcon, PlusIcon, RefreshCwIcon, SearchIcon, UploadIcon } from 'lucide-react';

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

type UsersHeaderProps = {
  exporting: boolean;
  onRefresh(): void;
  onExport(): void;
  onOpenImport(): void;
  onCreate(): void;
};

export function UsersHeader({
  exporting,
  onRefresh,
  onExport,
  onOpenImport,
  onCreate
}: UsersHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('users.title')}</h1>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
          <RefreshCwIcon className="size-3.5" />
          {t('users.refresh')}
        </Button>
        <Button type="button" variant="outline" size="sm" disabled={exporting} onClick={onExport}>
          <DownloadIcon className="size-3.5" />
          {exporting ? t('users.export.exporting') : t('users.export.action')}
        </Button>
        <Button type="button" variant="outline" size="sm" onClick={onOpenImport}>
          <UploadIcon className="size-3.5" />
          {t('users.batchAdd')}
        </Button>
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('users.create')}
        </Button>
      </div>
    </header>
  );
}

type UsersFilterBarProps = {
  searchInput: string;
  statusFilter: string;
  tagFilter: string;
  orgFilter: string;
  statusItems: Option[];
  tagFilterItems: Option[];
  orgFilterItems: Option[];
  onSearchInputChange(value: string): void;
  onSearch(): void;
  onStatusFilterChange(value: string): void;
  onTagFilterChange(value: string): void;
  onOrgFilterChange(value: string): void;
};

export function UsersFilterBar({
  searchInput,
  statusFilter,
  tagFilter,
  orgFilter,
  statusItems,
  tagFilterItems,
  orgFilterItems,
  onSearchInputChange,
  onSearch,
  onStatusFilterChange,
  onTagFilterChange,
  onOrgFilterChange
}: UsersFilterBarProps) {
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
          placeholder={t('users.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('users.search')}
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
      <Select
        value={orgFilter}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onOrgFilterChange(String(value));
        }}
        items={orgFilterItems}
      >
        <SelectTrigger size="sm" className="w-40" aria-label={t('users.organizationFilter')}>
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {orgFilterItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      <Select
        value={tagFilter}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onTagFilterChange(String(value));
        }}
        items={tagFilterItems}
      >
        <SelectTrigger size="sm" className="w-32" aria-label={t('users.tagsFilter')}>
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {tagFilterItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}
