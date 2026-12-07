import { Trash2Icon, UserPlusIcon } from 'lucide-react';

import type { RoleMemberView, RoleView } from '@brainid/api-client';
import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  Skeleton
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { roleMemberName } from '../model';

type RoleMembersDialogProps = {
  role: RoleView | null;
  members: RoleMemberView[];
  membersLoading: boolean;
  candidates: RoleMemberView[];
  candidatesLoading: boolean;
  candidateSearch: string;
  selectedCandidates: Set<string>;
  memberAction: boolean;
  onCandidateSearchChange(value: string): void;
  onToggleCandidate(id: string | undefined, checked: boolean): void;
  onAddMembers(): void;
  onRemoveMember(member: RoleMemberView): void;
  onClose(): void;
};

export function RoleMembersDialog({
  role,
  members,
  membersLoading,
  candidates,
  candidatesLoading,
  candidateSearch,
  selectedCandidates,
  memberAction,
  onCandidateSearchChange,
  onToggleCandidate,
  onAddMembers,
  onRemoveMember,
  onClose
}: RoleMembersDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog
      open={Boolean(role)}
      onOpenChange={(open) => {
        if (!open) {
          onClose();
        }
      }}
    >
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{t('roles.members.title')}</DialogTitle>
          <DialogDescription>
            {t('roles.members.description', { name: role?.roleName ?? '' })}
          </DialogDescription>
        </DialogHeader>
        <div className="space-y-4">
          <div>
            <p className="mb-2 text-sm font-medium">{t('roles.members.current')}</p>
            <div className="max-h-40 space-y-1 overflow-y-auto rounded-lg border p-2">
              {membersLoading ? (
                <Skeleton className="h-16 w-full" />
              ) : members.length === 0 ? (
                <p className="py-4 text-center text-sm text-muted-foreground">
                  {t('roles.members.empty')}
                </p>
              ) : (
                members.map((member) => (
                  <div
                    key={member.id}
                    className="flex items-center gap-2 rounded-md px-2 py-1.5 hover:bg-muted"
                  >
                    <span className="min-w-0 flex-1 truncate text-sm">
                      {roleMemberName(member)}
                    </span>
                    <span className="shrink-0 text-xs text-muted-foreground">
                      {member.username}
                    </span>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      aria-label={t('roles.members.remove')}
                      className="text-destructive hover:text-destructive"
                      disabled={memberAction}
                      onClick={() => onRemoveMember(member)}
                    >
                      <Trash2Icon className="size-3.5" />
                    </Button>
                  </div>
                ))
              )}
            </div>
          </div>

          <div>
            <p className="mb-2 text-sm font-medium">{t('roles.members.addTitle')}</p>
            <Input
              value={candidateSearch}
              onChange={(event) => onCandidateSearchChange(event.target.value)}
              placeholder={t('roles.members.searchPlaceholder')}
              className="mb-2"
            />
            <div className="max-h-40 space-y-1 overflow-y-auto rounded-lg border p-2">
              {candidatesLoading ? (
                <Skeleton className="h-16 w-full" />
              ) : candidates.length === 0 ? (
                <p className="py-4 text-center text-sm text-muted-foreground">
                  {t('roles.members.noCandidates')}
                </p>
              ) : (
                candidates.map((candidate) => {
                  const id = candidate.memberId ?? candidate.id ?? '';
                  return (
                    <label
                      key={id}
                      className="flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 hover:bg-muted"
                    >
                      <Checkbox
                        checked={selectedCandidates.has(id)}
                        onCheckedChange={(value) => onToggleCandidate(id, value === true)}
                      />
                      <span className="min-w-0 flex-1 truncate text-sm">
                        {roleMemberName(candidate)}
                      </span>
                      <span className="shrink-0 text-xs text-muted-foreground">
                        {candidate.username}
                      </span>
                    </label>
                  );
                })
              )}
            </div>
          </div>
        </div>
        <DialogFooter className="mt-2">
          <Button type="button" variant="outline" onClick={onClose}>
            {t('roles.members.close')}
          </Button>
          <Button
            type="button"
            disabled={memberAction || selectedCandidates.size === 0}
            onClick={onAddMembers}
          >
            <UserPlusIcon className="size-4" />
            {t('roles.members.add', { count: selectedCandidates.size })}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
