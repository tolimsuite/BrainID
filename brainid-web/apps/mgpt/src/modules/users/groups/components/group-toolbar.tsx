import type { FormEvent } from 'react';

import { SearchIcon } from 'lucide-react';

import { Button, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

interface GroupToolbarProps {
  searchInput: string;
  onSearchInputChange: (value: string) => void;
  onSearch: (event: FormEvent<HTMLFormElement>) => void;
}

export function GroupToolbar({ searchInput, onSearchInputChange, onSearch }: GroupToolbarProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-center gap-2 border-b p-3">
      <form onSubmit={onSearch} className="flex flex-1 items-center gap-2">
        <Input
          value={searchInput}
          onChange={(event) => onSearchInputChange(event.target.value)}
          placeholder={t('groups.searchPlaceholder')}
          className="h-8 max-w-xs"
        />
        <Button type="submit" variant="outline" size="sm">
          <SearchIcon className="size-3.5" />
          {t('groups.search')}
        </Button>
      </form>
    </div>
  );
}
