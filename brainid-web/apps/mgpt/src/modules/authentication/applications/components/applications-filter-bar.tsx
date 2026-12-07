import { useMemo, type FormEvent } from 'react';

import { SearchIcon } from 'lucide-react';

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

type ApplicationsFilterBarProps = {
  searchInput: string;
  onSearchInputChange(value: string): void;
  onSearch(): void;
  statusFilter: string;
  onStatusFilterChange(value: string): void;
};

export function ApplicationsFilterBar({
  searchInput,
  onSearchInputChange,
  onSearch,
  statusFilter,
  onStatusFilterChange
}: ApplicationsFilterBarProps) {
  const { t } = useI18n();

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('applications.status.all') },
      { value: String(STATUS_ACTIVE), label: t('applications.status.active') },
      { value: String(STATUS_DISABLED), label: t('applications.status.disabled') }
    ],
    [t]
  );

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onSearch();
  }

  return (
    <div className="flex flex-wrap items-center gap-2 border-b p-3">
      <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
        <Input
          value={searchInput}
          onChange={(event) => onSearchInputChange(event.target.value)}
          placeholder={t('applications.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('applications.search')}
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
