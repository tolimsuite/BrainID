import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type MfaSetup, type MfaStatus } from '../../../utils/uc-api';

export function useMfaSettings() {
  const { t } = useI18n();
  const [status, setStatus] = useState<MfaStatus | null>(null);
  const [setup, setSetup] = useState<MfaSetup | null>(null);
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [confirmDisable, setConfirmDisable] = useState(false);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  async function load() {
    try {
      setLoadFailed(false);
      setStatus(await ucApi.mfaStatus());
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('mfa.loadFailed')), { id: 'mfa-status' });
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

  async function generate() {
    setBusy(true);
    try {
      setSetup(await ucApi.mfaGenerate());
      setCode('');
      setPassword('');
    } catch (error) {
      toast.error(describeError(error, t('mfa.failed')), { id: 'mfa-generate' });
    } finally {
      setBusy(false);
    }
  }

  async function bind() {
    if (!setup?.secret || !password) {
      return;
    }
    setBusy(true);
    try {
      await ucApi.mfaBind({ secret: setup.secret, code, password });
      setSetup(null);
      setCode('');
      setPassword('');
      toast.success(t('mfa.bound'), { id: 'mfa-bind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('mfa.invalid')), { id: 'mfa-bind' });
    } finally {
      setBusy(false);
    }
  }

  async function disable() {
    if (!password) {
      return;
    }
    setConfirmDisable(false);
    setBusy(true);
    try {
      await ucApi.mfaUnbind(password);
      setPassword('');
      toast.success(t('mfa.unbound'), { id: 'mfa-unbind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('mfa.failed')), { id: 'mfa-unbind' });
    } finally {
      setBusy(false);
    }
  }

  async function copySecret() {
    if (!setup?.secret) {
      return;
    }
    try {
      await navigator.clipboard.writeText(setup.secret);
      toast.success(t('mfa.secretCopied'), { id: 'mfa-copy' });
    } catch {
      toast.error(t('mfa.copyFailed'), { id: 'mfa-copy' });
    }
  }

  return {
    status,
    setup,
    code,
    password,
    busy,
    confirmDisable,
    loadFailed,
    retry: () => setLoadNonce((value) => value + 1),
    setCode,
    setPassword,
    setConfirmDisable,
    generate,
    bind,
    disable,
    copySecret
  };
}
