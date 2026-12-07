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

interface SessionToolbarProps {
  searchInput: string;
  loginTypeFilter: string;
  loginTypeItems: SelectOption[];
  onSearchInputChange: (value: string) => void;
  onSearch: (event: FormEvent<HTMLFormElement>) => void;
  onLoginTypeChange: (value: string) => void;
}

export function SessionToolbar({
  searchInput,
  loginTypeFilter,
  loginTypeItems,
  onSearchInputChange,
  onSearch,
  onLoginTypeChange
}: SessionToolbarProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-center gap-2 border-b p-3">
      <form onSubmit={onSearch} className="flex flex-1 items-center gap-2">
        <Input
          value={searchInput}
          onChange={(event) => onSearchInputChange(event.target.value)}
          placeholder={t('sessions.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('sessions.search')}
        </Button>
      </form>
      <Select
        value={loginTypeFilter}
        onValueChange={(value) => {
          if (!value) {
            return;
          }
          onLoginTypeChange(String(value));
        }}
        items={loginTypeItems}
      >
        <SelectTrigger size="sm" className="w-40">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {loginTypeItems.map((item) => (
            <SelectItem key={item.value} value={item.value}>
              {item.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}
