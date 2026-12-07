import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type PasskeyView } from '../../../utils/uc-api';
import { bytesToBase64Url, creationOptions } from '../model';

export function usePasskeys() {
  const { t } = useI18n();
  const [passkeys, setPasskeys] = useState<PasskeyView[] | null>(null);
  const [disabled, setDisabled] = useState(false);
  const [busy, setBusy] = useState(false);
  const [renaming, setRenaming] = useState<PasskeyView | null>(null);
  const [renameValue, setRenameValue] = useState('');
  const [deleting, setDeleting] = useState<PasskeyView | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  async function load() {
    try {
      setLoadFailed(false);
      setPasskeys(await ucApi.passkeys());
      setDisabled(false);
    } catch (error) {
      if ((error as { response?: { status?: number } }).response?.status === 404) {
        setDisabled(true);
        setPasskeys([]);
        return;
      }
      setLoadFailed(true);
      toast.error(describeError(error, t('passkey.loadFailed')), { id: 'passkey-load' });
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

  async function register() {
    if (!window.PublicKeyCredential) {
      toast.error(t('passkey.unsupported'), { id: 'passkey-register' });
      return;
    }
    setBusy(true);
    try {
      const options = await ucApi.passkeyOptions();
      const credential = (await navigator.credentials.create({
        publicKey: creationOptions(options)
      })) as PublicKeyCredential | null;
      if (!credential) {
        throw new Error('Passkey registration was cancelled');
      }
      const response = credential.response as AuthenticatorAttestationResponse;
      await ucApi.passkeyRegister({
        challengeId: options.challengeId,
        credentialId: credential.id,
        attestationObject: bytesToBase64Url(response.attestationObject),
        clientDataJSON: bytesToBase64Url(response.clientDataJSON)
      });
      toast.success(t('passkey.registered'), { id: 'passkey-register' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('passkey.failed')), {
        id: 'passkey-register',
        duration: 8000
      });
    } finally {
      setBusy(false);
    }
  }

  function startRename(passkey: PasskeyView) {
    setRenaming(passkey);
    setRenameValue(passkey.displayName ?? '');
  }

  async function submitRename() {
    if (!renaming?.credentialId || !renameValue.trim()) {
      return;
    }
    try {
      await ucApi.passkeyRename(renaming.credentialId, renameValue.trim());
      setRenaming(null);
      toast.success(t('passkey.renamed'), { id: 'passkey-rename' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('passkey.failed')), { id: 'passkey-rename' });
    }
  }

  async function confirmRemove() {
    const passkey = deleting;
    setDeleting(null);
    if (!passkey?.credentialId) {
      return;
    }
    try {
      await ucApi.passkeyDelete(passkey.credentialId);
      toast.success(t('passkey.removed'), { id: 'passkey-delete' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('passkey.failed')), { id: 'passkey-delete' });
    }
  }

  return {
    passkeys,
    disabled,
    busy,
    renaming,
    renameValue,
    deleting,
    loadFailed,
    retry: () => setLoadNonce((value) => value + 1),
    setRenaming,
    setRenameValue,
    setDeleting,
    register,
    startRename,
    submitRename,
    confirmRemove
  };
}
