import { useEffect, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import type { TreeNodeView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import {
  createOrganization,
  fetchOrganization,
  fetchOrganizationTree,
  updateOrganization
} from '../../../../services/organizations';
import {
  emptyOrganizationEditorForm,
  organizationErrorMessage,
  toOrganizationEditorForm,
  toOrganizationPayload,
  type AccountItem,
  type AdvancedPolicy,
  type BasicProfile,
  type EnterprisePolicy,
  type OrganizationEditorForm,
  type PasswordPolicy,
  type SecurityPolicy
} from '../model';

export function useOrganizationEditor(organizationId?: string) {
  const { t } = useI18n();
  const navigate = useNavigate();
  const [form, setForm] = useState<OrganizationEditorForm>(() => emptyOrganizationEditorForm());
  const [treeNodes, setTreeNodes] = useState<TreeNodeView[]>([]);
  const [loading, setLoading] = useState(Boolean(organizationId));
  const [loadError, setLoadError] = useState('');
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    fetchOrganizationTree()
      .then((tree) => {
        if (active) {
          setTreeNodes(tree.nodes ?? []);
        }
      })
      .catch(() => {
        if (active) {
          setTreeNodes([]);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!organizationId) {
      setForm(emptyOrganizationEditorForm());
      setLoading(false);
      setLoadError('');
      return;
    }

    let active = true;
    setLoading(true);
    setLoadError('');
    fetchOrganization(organizationId)
      .then((organization) => {
        if (active) {
          setForm(toOrganizationEditorForm(organization));
        }
      })
      .catch((error) => {
        if (active) {
          setLoadError(organizationErrorMessage(error, i18n.t('organizations.loadFailed')));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [organizationId, reloadNonce]);

  function setField<K extends keyof OrganizationEditorForm>(
    key: K,
    value: OrganizationEditorForm[K]
  ) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function setBasicProfileField<K extends keyof BasicProfile>(key: K, value: BasicProfile[K]) {
    setForm((current) => ({
      ...current,
      basicProfile: { ...current.basicProfile, [key]: value }
    }));
  }

  function setPasswordPolicyField<K extends keyof PasswordPolicy>(
    key: K,
    value: PasswordPolicy[K]
  ) {
    setForm((current) => ({
      ...current,
      passwordPolicy: { ...current.passwordPolicy, [key]: value }
    }));
  }

  function setAccountItems(items: AccountItem[]) {
    setForm((current) => ({ ...current, accountItems: items }));
  }

  function setSecurityPolicyField<K extends keyof SecurityPolicy>(
    key: K,
    value: SecurityPolicy[K]
  ) {
    setForm((current) => ({
      ...current,
      securityPolicy: { ...current.securityPolicy, [key]: value }
    }));
  }

  function setEnterprisePolicyField<K extends keyof EnterprisePolicy>(
    key: K,
    value: EnterprisePolicy[K]
  ) {
    setForm((current) => ({
      ...current,
      enterprisePolicy: { ...current.enterprisePolicy, [key]: value }
    }));
  }

  function setAdvancedPolicyField<K extends keyof AdvancedPolicy>(
    key: K,
    value: AdvancedPolicy[K]
  ) {
    setForm((current) => ({
      ...current,
      advancedPolicy: { ...current.advancedPolicy, [key]: value }
    }));
  }

  async function save() {
    if (saving) {
      return;
    }
    if (!form.orgCode.trim()) {
      toast.error(t('organizations.form.codeRequired'), { id: 'organization-save' });
      return;
    }
    if (!form.orgName.trim()) {
      toast.error(t('organizations.form.nameRequired'), { id: 'organization-save' });
      return;
    }

    setSaving(true);
    try {
      const payload = toOrganizationPayload(form);
      if (organizationId) {
        await updateOrganization(payload);
        toast.success(t('organizations.updated'), { id: 'organization-save' });
      } else {
        await createOrganization(payload);
        toast.success(t('organizations.created'), { id: 'organization-save' });
      }
      void navigate({ to: '/users/organizations' });
    } catch (error) {
      toast.error(organizationErrorMessage(error, t('organizations.saveFailed')), {
        id: 'organization-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    form,
    treeNodes,
    loading,
    loadError,
    saving,
    setField,
    setBasicProfileField,
    setPasswordPolicyField,
    setAccountItems,
    setSecurityPolicyField,
    setEnterprisePolicyField,
    setAdvancedPolicyField,
    save,
    retry: () => setReloadNonce((value) => value + 1)
  };
}
