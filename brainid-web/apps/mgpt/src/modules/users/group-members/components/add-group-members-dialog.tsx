import type { FormEvent } from 'react';

import { UserPlusIcon } from 'lucide-react';

import type { GroupMemberView } from '@brainid/api-client';
import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { memberKey, memberName, type SelectOption } from '../model';

interface AddGroupMembersDialogProps {
  open: boolean;
  adding: boolean;
  groupId: string;
  groupItems: SelectOption[];
  candidateSearch: string;
  candidates: GroupMemberView[];
  candidatesLoading: boolean;
  selected: Set<string>;
  onGroupChange: (value: string | null) => void;
  onCandidateSearchChange: (value: string) => void;
  onToggleCandidate: (id: string | undefined, checked: boolean) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onOpenChange: (open: boolean) => void;
  onClose: () => void;
}

export function AddGroupMembersDialog({
  open,
  adding,
  groupId,
  groupItems,
  candidateSearch,
  candidates,
  candidatesLoading,
  selected,
  onGroupChange,
  onCandidateSearchChange,
  onToggleCandidate,
  onSubmit,
  onOpenChange,
  onClose
}: AddGroupMembersDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{t('groupMembers.addDialog.title')}</DialogTitle>
          <DialogDescription>{t('groupMembers.addDialog.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup>
            <Field>
              <FieldLabel>{t('groupMembers.addDialog.group')}</FieldLabel>
              <Select value={groupId} onValueChange={onGroupChange} items={groupItems}>
                <SelectTrigger className="w-full">
                  <SelectValue placeholder={t('groupMembers.addDialog.groupPlaceholder')} />
                </SelectTrigger>
                <SelectContent>
                  {groupItems.map((item) => (
                    <SelectItem key={item.value} value={item.value}>
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>

            <Field>
              <FieldLabel htmlFor="member-candidate-search">
                {t('groupMembers.addDialog.searchLabel')}
              </FieldLabel>
              <div className="flex items-center gap-2">
                <Input
                  id="member-candidate-search"
                  value={candidateSearch}
                  onChange={(event) => onCandidateSearchChange(event.target.value)}
                  placeholder={t('groupMembers.addDialog.searchPlaceholder')}
                />
              </div>
            </Field>

            <div className="max-h-64 space-y-1 overflow-y-auto rounded-lg border p-2">
              {candidatesLoading ? (
                <Skeleton className="h-20 w-full" />
              ) : candidates.length === 0 ? (
                <p className="py-8 text-center text-sm text-muted-foreground">
                  {t('groupMembers.addDialog.empty')}
                </p>
              ) : (
                candidates.map((candidate) => {
                  const id = memberKey(candidate);
                  return (
                    <label
                      key={id}
                      className="flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 hover:bg-muted"
                    >
                      <Checkbox
                        checked={selected.has(id)}
                        onCheckedChange={(value) => onToggleCandidate(id, value === true)}
                      />
                      <span className="min-w-0 flex-1 truncate text-sm">
                        {memberName(candidate)}
                      </span>
                      <span className="shrink-0 text-xs text-muted-foreground">
                        {candidate.username}
                      </span>
                    </label>
                  );
                })
              )}
            </div>
            <p className="text-xs text-muted-foreground">
              {t('groupMembers.addDialog.selected', { count: selected.size })}
            </p>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={adding} onClick={onClose}>
              {t('groupMembers.addDialog.cancel')}
            </Button>
            <Button type="submit" disabled={adding}>
              <UserPlusIcon className="size-4" />
              {adding ? t('groupMembers.addDialog.submitting') : t('groupMembers.addDialog.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
