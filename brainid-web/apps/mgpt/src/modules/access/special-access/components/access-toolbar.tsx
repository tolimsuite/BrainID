import { PlusIcon, RefreshCwIcon, SearchIcon } from 'lucide-react';

import { Button, Input } from '@brainid/share-ui';

import type { AccessSubjectType } from '../../../../services/access-control';
import { useI18n } from '../../../../i18n';
import type { SubjectOption } from '../model';
import { AccessSubjectSelector } from './access-subject-selector';

type AccessToolbarProps = {
  subjectType: AccessSubjectType;
  subjectId: string;
  includeDescendants: boolean;
  options: Record<AccessSubjectType, SubjectOption[]>;
  searchInput: string;
  onSubjectTypeChange(value: string): void;
  onSubjectIdChange(value: string | null): void;
  onIncludeDescendantsChange(checked: boolean): void;
  onSearchInputChange(value: string): void;
  onSearch(): void;
  onRefresh(): void;
  onAdd(): void;
};

export function AccessToolbar({
  subjectType,
  subjectId,
  includeDescendants,
  options,
  searchInput,
  onSubjectTypeChange,
  onSubjectIdChange,
  onIncludeDescendantsChange,
  onSearchInputChange,
  onSearch,
  onRefresh,
  onAdd
}: AccessToolbarProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-end gap-3 border-b border-border p-4">
      <AccessSubjectSelector
        subjectType={subjectType}
        subjectId={subjectId}
        includeDescendants={includeDescendants}
        options={options}
        onSubjectTypeChange={onSubjectTypeChange}
        onSubjectIdChange={onSubjectIdChange}
        onIncludeDescendantsChange={onIncludeDescendantsChange}
      />
      <div className="flex items-end gap-2">
        <Input
          value={searchInput}
          onChange={(event) => onSearchInputChange(event.target.value)}
          placeholder={t('accessControl.searchPlaceholder')}
          className="w-60"
        />
        <Button type="button" variant="outline" onClick={onSearch}>
          <SearchIcon className="size-4" />
          {t('accessControl.search')}
        </Button>
        <Button type="button" variant="ghost" onClick={onRefresh}>
          <RefreshCwIcon className="size-4" />
          {t('accessControl.refresh')}
        </Button>
      </div>
      <div className="ml-auto">
        <Button type="button" variant="brand" onClick={onAdd}>
          <PlusIcon className="size-4" />
          {t('accessControl.add')}
        </Button>
      </div>
    </div>
  );
}
