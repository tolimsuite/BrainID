import { useEffect, useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type IdentityVerification } from '../../../utils/uc-api';

export function useIdentityVerification() {
  const { t } = useI18n();
  const [verification, setVerification] = useState<IdentityVerification | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [starting, setStarting] = useState(false);
  const [completing, setCompleting] = useState(false);
  const [reference, setReference] = useState('');

  async function load() {
    setLoading(true);
    try {
      setLoadFailed(false);
      const view = await ucApi.identityStatus();
      setVerification(view);
      setReference(view.reference ?? '');
    } catch (error) {
      if ((error as { response?: { status?: number } }).response?.status === 404) {
        setVerification(null);
        setLoadFailed(false);
        return;
      }
      setLoadFailed(true);
      toast.error(describeError(error, t('identity.loadFailed')), { id: 'identity-load' });
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

  async function start() {
    if (starting) {
      return;
    }
    setStarting(true);
    try {
      const view = await ucApi.identityStart();
      setVerification(view);
      setReference(view.reference ?? '');
      toast.success(t('identity.started'), { id: 'identity-start' });
    } catch (error) {
      toast.error(describeError(error, t('identity.startFailed')), {
        id: 'identity-start',
        duration: 8000
      });
    } finally {
      setStarting(false);
    }
  }

  async function complete(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (completing) {
      return;
    }
    const value = reference.trim();
    if (!value) {
      toast.error(t('identity.referenceRequired'), { id: 'identity-complete' });
      return;
    }
    setCompleting(true);
    try {
      const view = await ucApi.identityComplete(value);
      setVerification(view);
      toast.success(t('identity.completed'), { id: 'identity-complete' });
    } catch (error) {
      toast.error(describeError(error, t('identity.completeFailed')), {
        id: 'identity-complete',
        duration: 8000
      });
    } finally {
      setCompleting(false);
    }
  }

  return {
    verification,
    loading,
    loadFailed,
    starting,
    completing,
    reference,
    retry: () => setLoadNonce((value) => value + 1),
    setReference,
    start,
    complete
  };
}
