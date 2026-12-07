import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { fetchApplicationOptions, type ApplicationSummary } from '../../../../services/app-admin';
import {
  fetchGroupPermissions,
  fetchRolePermissions,
  updateGroupPermissions,
  updateRolePermissions
} from '../../../../services/authorization-admin';
import { fetchGroups } from '../../../../services/groups';
import { fetchRoles } from '../../../../services/roles';
import { describeError } from '../../../../utils/errors';
import { splitResourceIds, subjectIds, type SubjectOption } from '../model';

export function usePermissionTemplates() {
  const { t } = useI18n();
  const [apps, setApps] = useState<ApplicationSummary[]>([]);
  const [appId, setAppId] = useState('');
  const [groups, setGroups] = useState<SubjectOption[]>([]);
  const [roles, setRoles] = useState<SubjectOption[]>([]);
  const [groupId, setGroupId] = useState('');
  const [roleId, setRoleId] = useState('');
  const [groupResources, setGroupResources] = useState('');
  const [roleResources, setRoleResources] = useState('');
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    fetchApplicationOptions()
      .then((rows) => {
        setApps(rows);
        setAppId((current) => current || rows[0]?.id || '');
      })
      .catch((error) =>
        toast.error(describeError(error, t('common.loadFailed')), {
          id: 'permission-template-apps'
        })
      );
    fetchGroups({ pageNumber: 1, pageSize: 100 })
      .then((result) =>
        setGroups(
          (result.rows ?? [])
            .map((row) => ({
              id: row.id ?? '',
              name: row.groupName || row.groupCode || row.id || ''
            }))
            .filter((row) => row.id)
        )
      )
      .catch(() => undefined);
  }, [t]);

  useEffect(() => {
    if (!appId) {
      return;
    }
    fetchRoles({ appId, pageNumber: 1, pageSize: 100 })
      .then((result) =>
        setRoles(
          (result.rows ?? [])
            .map((row) => ({
              id: row.id ?? '',
              name: row.roleName || row.roleCode || row.id || ''
            }))
            .filter((row) => row.id)
        )
      )
      .catch(() => setRoles([]));
  }, [appId]);

  async function loadGroupPermissions() {
    if (!appId || !groupId) {
      return;
    }
    setLoading(true);
    try {
      setGroupResources(subjectIds(await fetchGroupPermissions(appId, groupId)));
    } catch (error) {
      toast.error(describeError(error, t('common.loadFailed')), {
        id: 'permission-template-group-load'
      });
    } finally {
      setLoading(false);
    }
  }

  async function loadRolePermissions() {
    if (!appId || !roleId) {
      return;
    }
    setLoading(true);
    try {
      setRoleResources(subjectIds(await fetchRolePermissions(appId, roleId)));
    } catch (error) {
      toast.error(describeError(error, t('common.loadFailed')), {
        id: 'permission-template-role-load'
      });
    } finally {
      setLoading(false);
    }
  }

  async function saveGroupPermissions() {
    if (!appId || !groupId) {
      return;
    }
    setSaving(true);
    try {
      await updateGroupPermissions(appId, groupId, splitResourceIds(groupResources));
      toast.success(t('common.updated'), { id: 'permission-template-group-save' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'permission-template-group-save'
      });
    } finally {
      setSaving(false);
    }
  }

  async function saveRolePermissions() {
    if (!appId || !roleId) {
      return;
    }
    setSaving(true);
    try {
      await updateRolePermissions(appId, roleId, splitResourceIds(roleResources));
      toast.success(t('common.updated'), { id: 'permission-template-role-save' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'permission-template-role-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    apps,
    appId,
    setAppId,
    groups,
    roles,
    groupId,
    setGroupId,
    roleId,
    setRoleId,
    groupResources,
    setGroupResources,
    roleResources,
    setRoleResources,
    loading,
    saving,
    loadGroupPermissions,
    loadRolePermissions,
    saveGroupPermissions,
    saveRolePermissions
  };
}
