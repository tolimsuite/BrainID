import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { addMemberToGroups, addMemberToRoles } from '../../../../services/identity-tools';
import { describeError } from '../../../../utils/errors';

export function useBulkMembership() {
  const { t } = useI18n();
  const [groupBulk, setGroupBulk] = useState({ username: '', groupIds: '' });
  const [roleBulk, setRoleBulk] = useState({ username: '', roleIds: '', roleNames: '' });
  const [bulkSaving, setBulkSaving] = useState(false);

  async function submitGroupBulk(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (bulkSaving) {
      return;
    }
    setBulkSaving(true);
    try {
      await addMemberToGroups(
        groupBulk.username.trim(),
        groupBulk.groupIds
          .split(',')
          .map((id) => id.trim())
          .filter(Boolean)
      );
      toast.success(t('identityTools.bulkDone'), { id: 'identity-bulk-group' });
      setGroupBulk({ username: '', groupIds: '' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'identity-bulk-group'
      });
    } finally {
      setBulkSaving(false);
    }
  }

  async function submitRoleBulk(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (bulkSaving) {
      return;
    }
    setBulkSaving(true);
    try {
      await addMemberToRoles(
        roleBulk.username.trim(),
        roleBulk.roleIds
          .split(',')
          .map((id) => id.trim())
          .filter(Boolean),
        roleBulk.roleNames
          .split(',')
          .map((name) => name.trim())
          .filter(Boolean)
      );
      toast.success(t('identityTools.bulkDone'), { id: 'identity-bulk-role' });
      setRoleBulk({ username: '', roleIds: '', roleNames: '' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'identity-bulk-role'
      });
    } finally {
      setBulkSaving(false);
    }
  }

  return {
    groupBulk,
    setGroupBulk,
    roleBulk,
    setRoleBulk,
    bulkSaving,
    submitGroupBulk,
    submitRoleBulk
  };
}

export type BulkMembershipState = ReturnType<typeof useBulkMembership>;
