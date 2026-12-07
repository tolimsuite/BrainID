import { useEffect, useState, type FormEvent } from 'react';

import type { PasswordPolicy } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { fetchPasswordPolicy, updatePasswordPolicy } from '../../../../services/password-policy';
import { describeError } from '../../../../utils/errors';
import {
  buildPasswordPolicyRequest,
  emptyPasswordPolicyForm,
  toPasswordPolicyForm,
  type PasswordPolicyForm
} from '../model';

export function usePasswordPolicySettings() {
  const { t } = useI18n();

  const [form, setForm] = useState<PasswordPolicyForm>(() => emptyPasswordPolicyForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchPasswordPolicy()
      .then((policy) => {
        if (!active || !policy) {
          return;
        }
        setForm(toPasswordPolicyForm(policy));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('passwordPolicy.loadFailed')), {
          id: 'password-policy-load',
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [reloadNonce]);

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  function setField<K extends keyof PasswordPolicyForm>(key: K, value: PasswordPolicyForm[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }

    let request: PasswordPolicy;
    try {
      request = buildPasswordPolicyRequest(form, t);
    } catch (error) {
      toast.error(describeError(error, t('passwordPolicy.saveFailed')), {
        id: 'password-policy-save'
      });
      return;
    }

    setSaving(true);
    try {
      await updatePasswordPolicy(request);
      toast.success(t('passwordPolicy.saved'), { id: 'password-policy-save' });
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('passwordPolicy.saveFailed')), {
        id: 'password-policy-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return { form, loading, failed, saving, setField, reload, handleSubmit };
}
