import { useEffect, useState } from 'react';

import type { RoleMemberView, RoleView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  addRoleMembers,
  deleteRoleMembers,
  fetchRoleMembers,
  fetchRoleMembersNotInRole
} from '../../../../services/roles';
import { describeError } from '../../../../utils/errors';
import { roleMemberName } from '../model';

export function useRoleMembers() {
  const { t } = useI18n();
  const [memberRole, setMemberRole] = useState<RoleView | null>(null);
  const [members, setMembers] = useState<RoleMemberView[]>([]);
  const [membersLoading, setMembersLoading] = useState(false);
  const [candidates, setCandidates] = useState<RoleMemberView[]>([]);
  const [candidatesLoading, setCandidatesLoading] = useState(false);
  const [candidateSearch, setCandidateSearch] = useState('');
  const [selectedCandidates, setSelectedCandidates] = useState<Set<string>>(() => new Set());
  const [memberAction, setMemberAction] = useState(false);

  useEffect(() => {
    if (!memberRole?.id) {
      setMembers([]);
      setCandidates([]);
      return;
    }
    let active = true;
    setMembersLoading(true);
    fetchRoleMembers({ roleId: memberRole.id, pageNumber: 1, pageSize: 100 })
      .then((result) => {
        if (active) {
          setMembers(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          setMembers([]);
          toast.error(describeError(error, t('roles.members.loadFailed')), {
            id: 'role-members-load'
          });
        }
      })
      .finally(() => {
        if (active) {
          setMembersLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [memberRole, t]);

  useEffect(() => {
    if (!memberRole?.id) {
      return;
    }
    let active = true;
    setCandidatesLoading(true);
    fetchRoleMembersNotInRole({
      roleId: memberRole.id,
      memberName: candidateSearch || undefined,
      pageNumber: 1,
      pageSize: 100
    })
      .then((result) => {
        if (active) {
          setCandidates(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          setCandidates([]);
          toast.error(describeError(error, t('roles.members.loadFailed')), {
            id: 'role-members-candidates'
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
  }, [candidateSearch, memberRole, t]);

  function openMembers(role: RoleView) {
    setMemberRole(role);
    setCandidateSearch('');
    setSelectedCandidates(new Set());
  }

  function closeMembers() {
    setMemberRole(null);
  }

  function toggleCandidate(id: string | undefined, checked: boolean) {
    if (!id) {
      return;
    }
    setSelectedCandidates((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  async function addMembers() {
    if (!memberRole?.id || selectedCandidates.size === 0 || memberAction) {
      return;
    }
    const selected = candidates.filter((candidate) =>
      selectedCandidates.has(candidate.memberId ?? candidate.id ?? '')
    );
    setMemberAction(true);
    try {
      await addRoleMembers({
        roleId: memberRole.id,
        roleName: memberRole.roleName,
        memberId: selected.map((candidate) => candidate.memberId ?? candidate.id ?? '').join(','),
        memberName: selected.map((candidate) => roleMemberName(candidate)).join(','),
        type: 'USER'
      });
      toast.success(t('roles.members.added'), { id: 'role-members' });
      setSelectedCandidates(new Set());
      setMemberRole({ ...memberRole });
    } catch (error) {
      toast.error(describeError(error, t('roles.members.addFailed')), {
        id: 'role-members'
      });
    } finally {
      setMemberAction(false);
    }
  }

  async function removeMember(member: RoleMemberView) {
    if (!member.id || memberAction) {
      return;
    }
    setMemberAction(true);
    try {
      await deleteRoleMembers([member.id]);
      toast.success(t('roles.members.removed'), { id: 'role-members' });
      setMemberRole(memberRole ? { ...memberRole } : null);
    } catch (error) {
      toast.error(describeError(error, t('roles.members.removeFailed')), {
        id: 'role-members'
      });
    } finally {
      setMemberAction(false);
    }
  }

  return {
    memberRole,
    members,
    membersLoading,
    candidates,
    candidatesLoading,
    candidateSearch,
    setCandidateSearch,
    selectedCandidates,
    memberAction,
    openMembers,
    closeMembers,
    toggleCandidate,
    addMembers,
    removeMember
  };
}
