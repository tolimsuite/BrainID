import { useCallback, useEffect, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import type { BrainIdSession, DeviceApproval } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { deviceApprovalUrl } from '../../../utils/device';
import { describeError, errorStatus, localizeError } from '../../../utils/errors';
import type { DecisionChoice } from '../model';

export function useDeviceApproval(userCode: string) {
  const navigate = useNavigate();
  const [checking, setChecking] = useState(false);
  const [approval, setApproval] = useState<DeviceApproval | null>(null);
  const [account, setAccount] = useState('');
  const [loadError, setLoadError] = useState('');
  const [submitting, setSubmitting] = useState<'approve' | 'deny' | null>(null);
  const [decision, setDecision] = useState<DecisionChoice | null>(null);
  const [reloadNonce, setReloadNonce] = useState(0);

  const goToLogin = useCallback(() => {
    navigate({
      to: '/login',
      search: { redirect_uri: deviceApprovalUrl(window.location.origin, userCode) },
      replace: true
    });
  }, [navigate, userCode]);

  const backToSignIn = useCallback(() => {
    navigate({ to: '/login', replace: true });
  }, [navigate]);

  const useAnotherCode = useCallback(() => {
    navigate({ to: '/device', replace: true });
  }, [navigate]);

  useEffect(() => {
    if (!userCode) {
      return undefined;
    }
    let cancelled = false;
    setChecking(true);
    setLoadError('');
    setApproval(null);
    setDecision(null);

    void (async () => {
      let session: BrainIdSession | null;
      try {
        session = await authClient.currentSession();
      } catch {
        session = null;
      }
      if (cancelled) {
        return;
      }
      if (!session || (session.twoFactor ?? 0) > 0) {
        goToLogin();
        return;
      }
      setAccount(session.user.displayName || session.user.username || '');
      try {
        const result = await authClient.deviceApproval(userCode);
        if (!cancelled) {
          setApproval(result);
        }
      } catch (error) {
        if (cancelled) {
          return;
        }
        if (errorStatus(error) === 401) {
          goToLogin();
          return;
        }
        const message = localizeError(error, i18n.t('device.loadFailed'), (key) => i18n.t(key));
        setLoadError(message);
        toast.error(message, { id: 'device-error', duration: 8000 });
      } finally {
        if (!cancelled) {
          setChecking(false);
        }
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [goToLogin, reloadNonce, userCode]);

  async function submitDecision(approve: boolean) {
    if (submitting) {
      return;
    }
    setSubmitting(approve ? 'approve' : 'deny');
    try {
      await authClient.decideDevice(userCode, approve);
      setDecision(approve ? 'APPROVED' : 'DENIED');
      toast.success(i18n.t(approve ? 'device.resultApprovedTitle' : 'device.resultDeniedTitle'), {
        id: 'device-decision'
      });
    } catch (error) {
      toast.error(describeError(error, i18n.t('device.failed')), {
        id: 'device-error',
        duration: 8000
      });
    } finally {
      setSubmitting(null);
    }
  }

  const retry = useCallback(() => setReloadNonce((value) => value + 1), []);

  return {
    checking,
    approval,
    account,
    loadError,
    submitting,
    decision,
    submitDecision,
    goToLogin,
    backToSignIn,
    useAnotherCode,
    retry
  };
}
