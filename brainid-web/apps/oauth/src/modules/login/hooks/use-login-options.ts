import { useCallback, useEffect, useRef, useState } from 'react';

import type { BrainIdLoginOptions } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';
import { trackLoginEvent } from '../../../utils/metrics';
import { captchaEnabled, toCaptchaSource } from '../model';

export function useLoginOptions() {
  const [options, setOptions] = useState<BrainIdLoginOptions | null>(null);
  const [loading, setLoading] = useState(true);
  const [optionsFailed, setOptionsFailed] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [captchaImage, setCaptchaImage] = useState('');
  const [captchaState, setCaptchaState] = useState('');
  const loadCaptchaRef = useRef<((current: BrainIdLoginOptions | null) => Promise<void>) | null>(
    null
  );

  const loadCaptcha = useCallback(async (current: BrainIdLoginOptions | null) => {
    if (!current || !captchaEnabled(current)) {
      return;
    }
    try {
      const image = await authClient.captcha(current.captcha ?? '', current.state ?? '');
      setCaptchaImage(toCaptchaSource(image.image));
      setCaptchaState(image.state ?? current.state ?? '');
    } catch (captchaError) {
      setCaptchaImage('');
      setCaptchaState(current.state ?? '');
      trackLoginEvent('captcha_failed');
      const message = describeError(captchaError, i18n.t('login.captchaFailed'));
      toast.error(message, {
        id: 'login-captcha',
        action: {
          label: i18n.t('common.retry'),
          onClick: () => {
            toast.dismiss('login-captcha');
            void loadCaptchaRef.current?.(current);
          }
        }
      });
    }
  }, []);

  loadCaptchaRef.current = loadCaptcha;

  const loadOptions = useCallback(async () => {
    setLoading(true);
    setOptionsFailed(false);
    const startedAt = performance.now();
    try {
      const next = await authClient.loginOptions();
      setOptions(next);
      setCaptchaState(next.state ?? '');
      await loadCaptcha(next);
      trackLoginEvent('login_options_loaded', {
        durationMs: Math.round(performance.now() - startedAt)
      });
    } catch (optionsError) {
      setOptionsFailed(true);
      trackLoginEvent('login_options_failed', {
        durationMs: Math.round(performance.now() - startedAt)
      });
      const title = i18n.t('login.loadFailed');
      const description = describeError(optionsError, title);
      toast.error(title, {
        id: 'login-options',
        description: description === title ? undefined : description,
        duration: 8000,
        action: {
          label: i18n.t('common.retry'),
          onClick: () => {
            toast.dismiss('login-options');
            setReloadNonce((value) => value + 1);
          }
        }
      });
    } finally {
      setLoading(false);
    }
  }, [loadCaptcha]);

  useEffect(() => {
    void loadOptions();
  }, [loadOptions, reloadNonce]);

  const retry = useCallback(() => setReloadNonce((value) => value + 1), []);

  return {
    options,
    loading,
    optionsFailed,
    captchaImage,
    captchaState,
    loadCaptcha,
    retry
  };
}
