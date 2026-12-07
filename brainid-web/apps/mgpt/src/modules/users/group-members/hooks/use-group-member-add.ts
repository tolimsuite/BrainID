import { useEffect, useState, type FormEvent } from 'react';

import type { GroupMemberView, GroupView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { addGroupMembers, fetchGroupMembersNotIn } from '../../../../services/group-members';
import { describeError } from '../../../../utils/errors';
import { memberKey, memberName } from '../model';

interface UseGroupMemberAddOptions {
  groups: GroupView[];
  groupFilter: string;
  onAdded: () => void;
}

export function useGroupMemberAdd({ groups, groupFilter, onAdded }: UseGroupMemberAddOptions) {
  const { t } = useI18n();

  const [open, setOpen] = useState(false);
  const [groupId, setGroupId] = useState('');
  const [candidateSearch, setCandidateSearch] = useState('');
  const [candidates, setCandidates] = useState<GroupMemberView[]>([]);
  const [candidatesLoading, setCandidatesLoading] = useState(false);
  const [selected, setSelected] = useState<Set<string>>(() => new Set());
  const [adding, setAdding] = useState(false);

  useEffect(() => {
    if (!open || !groupId) {
      setCandidates([]);
      return;
    }
    let active = true;
    setCandidatesLoading(true);
    fetchGroupMembersNotIn({
      pageNumber: 1,
      pageSize: 100,
      groupId,
      memberName: candidateSearch || undefined
    })
      .then((result) => {
        if (active) {
          setCandidates(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          setCandidates([]);
          toast.error(describeError(error, t('groupMembers.addDialog.loadFailed')), {
            id: 'group-members-candidates'
          });
        }
      })
      .finally(() => {
        if (active) {
          setCandidatesLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [candidateSearch, groupId, open, t]);

  function openDialog() {
    const initialGroup = groupFilter || groups[0]?.id || '';
    setGroupId(initialGroup);
    setCandidateSearch('');
    setSelected(new Set());
    setOpen(true);
  }

  function changeGroup(value: string | null) {
    setGroupId(String(value));
    setSelected(new Set());
  }

  function toggleCandidate(id: string | undefined, checked: boolean) {
    if (!id) {
      return;
    }
    setSelected((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  function closeDialog() {
    setOpen(false);
  }

  function handleOpenChange(value: boolean) {
    if (!adding) {
      setOpen(value);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (adding) {
      return;
    }
    if (!groupId) {
      toast.error(t('groupMembers.addDialog.groupRequired'), { id: 'group-members-add' });
      return;
    }
    if (selected.size === 0) {
      toast.error(t('groupMembers.addDialog.selectRequired'), { id: 'group-members-add' });
      return;
    }
    const chosen = candidates.filter((candidate) => selected.has(memberKey(candidate)));
    const group = groups.find((item) => item.id === groupId);

    setAdding(true);
    try {
      await addGroupMembers({
        groupId,
        groupName: group?.groupName,
        memberId: chosen.map((candidate) => memberKey(candidate)).join(','),
        memberName: chosen.map((candidate) => memberName(candidate)).join(','),
        type: 'USER'
      });
      toast.success(t('groupMembers.added'), { id: 'group-members-add' });
      setOpen(false);
      onAdded();
    } catch (error) {
      toast.error(describeError(error, t('groupMembers.addFailed')), {
        id: 'group-members-add'
      });
    } finally {
      setAdding(false);
    }
  }

  return {
    open,
    groupId,
    candidateSearch,
    candidates,
    candidatesLoading,
    selected,
    adding,
    openDialog,
    changeGroup,
    toggleCandidate,
    setCandidateSearch,
    closeDialog,
    handleOpenChange,
    submit
  };
}
