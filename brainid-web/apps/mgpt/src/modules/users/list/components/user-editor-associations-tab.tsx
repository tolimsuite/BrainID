import { useMemo, useState } from 'react';

import { SearchIcon } from 'lucide-react';

import type { GroupView } from '@brainid/api-client';
import { Badge, Checkbox, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { UserTagView } from '../../../../services/user-tags';
import type { UserEditorForm } from '../user-form';

type UserEditorAssociationsTabProps = {
  form: UserEditorForm;
  groups: GroupView[];
  tags: UserTagView[];
  onFieldChange<K extends keyof UserEditorForm>(key: K, value: UserEditorForm[K]): void;
};

export function UserEditorAssociationsTab({
  form,
  groups,
  tags,
  onFieldChange
}: UserEditorAssociationsTabProps) {
  const { t } = useI18n();
  const [groupSearch, setGroupSearch] = useState('');
  const [tagSearch, setTagSearch] = useState('');

  const visibleGroups = useMemo(() => {
    const query = groupSearch.trim().toLowerCase();
    return groups
      .filter(
        (group) =>
          (group.category !== 'dynamic' || Boolean(group.id && form.groupIds.includes(group.id))) &&
          (!query ||
            (group.groupName ?? '').toLowerCase().includes(query) ||
            (group.groupCode ?? '').toLowerCase().includes(query))
      )
      .sort((left, right) => (left.groupName ?? '').localeCompare(right.groupName ?? ''));
  }, [form.groupIds, groupSearch, groups]);

  const visibleTags = useMemo(() => {
    const query = tagSearch.trim().toLowerCase();
    return tags
      .filter((tag) => !query || tag.name.toLowerCase().includes(query))
      .sort((left, right) => left.name.localeCompare(right.name));
  }, [tagSearch, tags]);

  function toggleGroup(groupId: string, checked: boolean) {
    onFieldChange(
      'groupIds',
      checked ? [...form.groupIds, groupId] : form.groupIds.filter((id) => id !== groupId)
    );
  }

  function toggleTag(tagId: string, checked: boolean) {
    onFieldChange(
      'tagIds',
      checked ? [...form.tagIds, tagId] : form.tagIds.filter((id) => id !== tagId)
    );
  }

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <section className="space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-semibold">{t('users.editor.groupsTitle')}</h2>
            <p className="text-xs text-muted-foreground">{t('users.editor.groupsDescription')}</p>
          </div>
          <Badge variant="secondary">
            {t('users.editor.selectedCount', { count: form.groupIds.length })}
          </Badge>
        </div>
        <div className="relative">
          <SearchIcon className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={groupSearch}
            placeholder={t('users.editor.searchGroups')}
            className="h-8 pl-8"
            onChange={(event) => setGroupSearch(event.target.value)}
          />
        </div>
        <div className="max-h-96 space-y-1 overflow-y-auto rounded-lg border p-2">
          {visibleGroups.length === 0 ? (
            <p className="px-2 py-6 text-center text-sm text-muted-foreground">
              {t('users.editor.noGroups')}
            </p>
          ) : (
            visibleGroups.map((group) => (
              <label
                key={group.id}
                className="flex cursor-pointer items-center gap-3 rounded-md px-2 py-2 hover:bg-muted/50"
              >
                <Checkbox
                  checked={Boolean(group.id && form.groupIds.includes(group.id))}
                  onCheckedChange={(checked) => group.id && toggleGroup(group.id, checked === true)}
                />
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-sm">{group.groupName}</span>
                  <span className="block truncate text-xs text-muted-foreground">
                    {group.groupCode || t('users.editor.noCode')}
                  </span>
                </span>
                {group.category ? (
                  <Badge variant="outline" className="shrink-0">
                    {group.category}
                  </Badge>
                ) : null}
              </label>
            ))
          )}
        </div>
      </section>

      <section className="space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-semibold">{t('users.editor.tagsTitle')}</h2>
            <p className="text-xs text-muted-foreground">{t('users.editor.tagsDescription')}</p>
          </div>
          <Badge variant="secondary">
            {t('users.editor.selectedCount', { count: form.tagIds.length })}
          </Badge>
        </div>
        <div className="relative">
          <SearchIcon className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={tagSearch}
            placeholder={t('users.editor.searchTags')}
            className="h-8 pl-8"
            onChange={(event) => setTagSearch(event.target.value)}
          />
        </div>
        <div className="max-h-96 space-y-1 overflow-y-auto rounded-lg border p-2">
          {visibleTags.length === 0 ? (
            <p className="px-2 py-6 text-center text-sm text-muted-foreground">
              {t('users.editor.noTags')}
            </p>
          ) : (
            visibleTags.map((tag) => (
              <label
                key={tag.id}
                className="flex cursor-pointer items-center gap-3 rounded-md px-2 py-2 hover:bg-muted/50"
              >
                <Checkbox
                  checked={form.tagIds.includes(tag.id)}
                  onCheckedChange={(checked) => toggleTag(tag.id, checked === true)}
                />
                <span className="flex min-w-0 flex-1 items-center gap-2">
                  <span
                    aria-hidden="true"
                    className="size-2.5 shrink-0 rounded-full bg-muted-foreground/30"
                    style={tag.color ? { backgroundColor: tag.color } : undefined}
                  />
                  <span className="truncate text-sm">{tag.name}</span>
                </span>
              </label>
            ))
          )}
        </div>
      </section>
    </div>
  );
}
