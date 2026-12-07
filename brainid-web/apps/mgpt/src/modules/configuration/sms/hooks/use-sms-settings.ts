import { useEffect, useMemo, useState, type FormEvent } from 'react';

import type { SmsProvider } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { fetchSmsProvider, updateSmsProvider } from '../../../../services/sms-provider';
import { describeError } from '../../../../utils/errors';
import {
  PROVIDER_OPTIONS,
  buildSmsProviderRequest,
  emptySmsSettingsForm,
  isEmailProvider,
  needsSdkAppId,
  needsSignName,
  toSmsSettingsForm,
  type SmsSettingsForm
} from '../model';

export function useSmsSettings() {
  const { t } = useI18n();

  const [form, setForm] = useState<SmsSettingsForm>(() => emptySmsSettingsForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSmsProvider()
      .then((provider) => {
        if (!active || !provider) {
          return;
        }
        setForm(toSmsSettingsForm(provider));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('smsSettings.loadFailed')), {
          id: 'sms-settings-load',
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

  const providerItems = useMemo(
    () => PROVIDER_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  const statusItems = useMemo(
    () => [
      { value: '1', label: t('smsSettings.status.active') },
      { value: '0', label: t('smsSettings.status.disabled') }
    ],
    [t]
  );

  function setField<K extends keyof SmsSettingsForm>(key: K, value: SmsSettingsForm[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function handleProviderChange(value: string) {
    const label = providerItems.find((item) => item.value === value)?.label ?? value;
    setForm((current) => ({
      ...current,
      provider: value,
      providerName: current.providerName.trim() ? current.providerName : label
    }));
  }

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }

    let request: SmsProvider;
    try {
      request = buildSmsProviderRequest(form, t);
    } catch (error) {
      toast.error(describeError(error, t('smsSettings.saveFailed')), {
        id: 'sms-settings-save'
      });
      return;
    }

    setSaving(true);
    try {
      await updateSmsProvider(request);
      toast.success(t('smsSettings.saved'), { id: 'sms-settings-save' });
      reload();
    } catch (error) {
      toast.error(describeError(error, t('smsSettings.saveFailed')), {
        id: 'sms-settings-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    form,
    loading,
    failed,
    saving,
    providerItems,
    statusItems,
    isEmailProvider: isEmailProvider(form.provider),
    needsSignName: needsSignName(form.provider),
    needsSdkAppId: needsSdkAppId(form.provider),
    setField,
    handleProviderChange,
    handleSubmit,
    reload
  };
}
