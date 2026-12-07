import type { FormEvent } from 'react';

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
import type { SelectOption } from '../model';

interface GroupMemberToolbarProps {
  searchInput: string;
  groupFilter: string;
  groupItems: SelectOption[];
  onSearchInputChange: (value: string) => void;
  onSearch: (event: FormEvent<HTMLFormElement>) => void;
  onGroupFilterChange: (value: string | null) => void;
}

export function GroupMemberToolbar({
  searchInput,
  groupFilter,
  groupItems,
  onSearchInputChange,
  onSearch,
  onGroupFilterChange
}: GroupMemberToolbarProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-center gap-2 border-b p-3">
      <form onSubmit={onSearch} className="flex flex-1 items-center gap-2">
        <Input
          value={searchInput}
          onChange={(event) => onSearchInputChange(event.target.value)}
          placeholder={t('groupMembers.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('groupMembers.search')}
        </Button>
      </form>
      <Select value={groupFilter} onValueChange={onGroupFilterChange} items={groupItems}>
        <SelectTrigger size="sm" className="w-44">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {groupItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}
