import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type MfaStatus } from '../../../utils/uc-api';
import { RECOVERY_CODES_FILE_NAME, recoveryCodesText } from '../model';

export function useMfaRecovery(status: MfaStatus) {
  const { t } = useI18n();
  const [remaining, setRemaining] = useState<number | null>(status.recoveryRemaining ?? null);
  const [codes, setCodes] = useState<string[] | null>(null);
  const [busy, setBusy] = useState(false);
  const [confirmRevoke, setConfirmRevoke] = useState(false);

  useEffect(() => {
    if (status.recoveryRemaining !== undefined) {
      setRemaining(status.recoveryRemaining);
    }
  }, [status.recoveryRemaining]);

  useEffect(() => {
    if (status.recoveryRemaining !== undefined) {
      return undefined;
    }
    let cancelled = false;
    void ucApi
      .mfaRecoveryStatus()
      .then((data) => {
        if (cancelled) {
          return;
        }
        if (data.remaining === undefined) {
          throw new Error(t('mfa.recoveryFailed'));
        }
        setRemaining(data.remaining);
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          toast.error(describeError(error, t('mfa.recoveryFailed')), { id: 'mfa-recovery' });
        }
      });
    return () => {
      cancelled = true;
    };
  }, [status.recoveryRemaining, t]);

  async function generateRecovery() {
    setBusy(true);
    try {
      const result = await ucApi.mfaRecoveryGenerate();
      if (!result.codes || result.codes.length === 0) {
        throw new Error(t('mfa.recoveryFailed'));
      }
      setCodes(result.codes);
      setRemaining(result.codes.length);
      toast.success(t('mfa.recoveryGenerated'), { id: 'mfa-recovery' });
    } catch (error) {
      toast.error(describeError(error, t('mfa.recoveryFailed')), { id: 'mfa-recovery' });
    } finally {
      setBusy(false);
    }
  }

  async function revokeRecovery() {
    setBusy(true);
    try {
      await ucApi.mfaRecoveryRevoke();
      setCodes(null);
      setRemaining(0);
      toast.success(t('mfa.recoveryRevoked'), { id: 'mfa-recovery' });
    } catch (error) {
      toast.error(describeError(error, t('mfa.recoveryFailed')), { id: 'mfa-recovery' });
    } finally {
      setBusy(false);
    }
  }

  async function copyCodes() {
    if (codes === null) {
      return;
    }
    try {
      await navigator.clipboard.writeText(recoveryCodesText(codes));
      toast.success(t('mfa.recoveryCopied'), { id: 'mfa-recovery-copy' });
    } catch {
      toast.error(t('mfa.recoveryCopyFailed'), { id: 'mfa-recovery-copy' });
    }
  }

  function downloadCodes() {
    if (codes === null) {
      return;
    }
    const blob = new Blob([recoveryCodesText(codes)], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = RECOVERY_CODES_FILE_NAME;
    document.body.append(anchor);
    anchor.click();
    anchor.remove();
    URL.revokeObjectURL(url);
  }

  return {
    remaining,
    codes,
    busy,
    confirmRevoke,
    setConfirmRevoke,
    generateRecovery,
    revokeRecovery,
    copyCodes,
    downloadCodes,
    closeCodes: () => setCodes(null)
  };
}
