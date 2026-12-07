import { useEffect, useMemo, useState, type FormEvent } from 'react';

import type { EmailSender } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { fetchEmailSender, updateEmailSender } from '../../../../services/email-sender';
import { describeError } from '../../../../utils/errors';
import {
  ENCODING_OPTIONS,
  PROTOCOL_OPTIONS,
  buildEmailSenderRequest,
  emailSelectItems,
  emptyEmailSettingsForm,
  toEmailSettingsForm,
  withCurrentOption,
  type EmailSettingsForm
} from '../model';

export function useEmailSettings() {
  const { t } = useI18n();

  const [form, setForm] = useState<EmailSettingsForm>(() => emptyEmailSettingsForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchEmailSender()
      .then((sender) => {
        if (!active || !sender) {
          return;
        }
        setForm(toEmailSettingsForm(sender));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('emailSettings.loadFailed')), {
          id: 'email-settings-load',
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

  const protocolItems = useMemo(
    () => emailSelectItems(withCurrentOption(PROTOCOL_OPTIONS, form.protocol)),
    [form.protocol]
  );

  const encodingItems = useMemo(
    () => emailSelectItems(withCurrentOption(ENCODING_OPTIONS, form.encoding)),
    [form.encoding]
  );

  const statusItems = useMemo(
    () => [
      { value: '1', label: t('emailSettings.status.active') },
      { value: '0', label: t('emailSettings.status.disabled') }
    ],
    [t]
  );

  function setField<K extends keyof EmailSettingsForm>(key: K, value: EmailSettingsForm[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }

    let request: EmailSender;
    try {
      request = buildEmailSenderRequest(form, t);
    } catch (error) {
      toast.error(describeError(error, t('emailSettings.saveFailed')), {
        id: 'email-settings-save'
      });
      return;
    }

    setSaving(true);
    try {
      await updateEmailSender(request);
      toast.success(t('emailSettings.saved'), { id: 'email-settings-save' });
      reload();
    } catch (error) {
      toast.error(describeError(error, t('emailSettings.saveFailed')), {
        id: 'email-settings-save'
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
    protocolItems,
    encodingItems,
    statusItems,
    setField,
    handleSubmit,
    reload
  };
}
