import { useEffect, useState, type FormEvent } from 'react';

import type { LdapContext } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import {
  fetchLdapContext,
  testLdapContext,
  updateLdapContext
} from '../../../../services/ldap-context';
import { describeError } from '../../../../utils/errors';
import { buildLdapRequest, emptyLdapForm, toLdapForm, type LdapForm } from '../model';

export function useLdapSettings() {
  const { t } = useI18n();

  const [form, setForm] = useState<LdapForm>(() => emptyLdapForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [testing, setTesting] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchLdapContext()
      .then((context) => {
        if (!active || !context) {
          return;
        }
        setForm(toLdapForm(context));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('ldap.loadFailed')), {
          id: 'ldap-load',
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

  function setField<K extends keyof LdapForm>(key: K, value: LdapForm[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || testing) {
      return;
    }

    let request: LdapContext;
    try {
      request = buildLdapRequest(form, t);
    } catch (error) {
      toast.error(describeError(error, t('ldap.saveFailed')), { id: 'ldap-save' });
      return;
    }

    setSaving(true);
    try {
      await updateLdapContext(request);
      toast.success(t('ldap.saved'), { id: 'ldap-save' });
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('ldap.saveFailed')), { id: 'ldap-save' });
    } finally {
      setSaving(false);
    }
  }

  async function handleTest() {
    if (saving || testing) {
      return;
    }
    setTesting(true);
    try {
      await testLdapContext();
      toast.success(t('ldap.testSuccess'), { id: 'ldap-test' });
    } catch (error) {
      toast.error(t('ldap.testFailed'), {
        id: 'ldap-test',
        description: describeError(error, t('ldap.testFailed'))
      });
    } finally {
      setTesting(false);
    }
  }

  return { form, loading, failed, saving, testing, setField, reload, handleSubmit, handleTest };
}
