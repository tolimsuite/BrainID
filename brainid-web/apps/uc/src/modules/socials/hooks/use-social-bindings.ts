import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type Socials } from '../../../utils/uc-api';
import type { UnbindTarget } from '../model';

export function useSocialBindings() {
  const { t } = useI18n();
  const [socials, setSocials] = useState<Socials | null>(null);
  const [busy, setBusy] = useState(false);
  const [unbinding, setUnbinding] = useState<UnbindTarget | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  async function load() {
    try {
      setLoadFailed(false);
      setSocials(await ucApi.socials());
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('socials.loadFailed')), { id: 'socials-load' });
    }
  }

  useEffect(() => {
    const social = new URLSearchParams(window.location.search).get('social');
    if (social === 'bound') {
      toast.success(t('socials.bound'), { id: 'socials-bound' });
    }
    if (social === 'error' || social === 'failed') {
      toast.error(t('socials.bindFailed'), { id: 'socials-bound' });
    }
    if (social) {
      window.history.replaceState(null, '', window.location.pathname);
    }
    void load();
  }, [loadNonce, t]);

  async function bind(provider: string) {
    setBusy(true);
    try {
      const result = await ucApi.socialAuthorize(provider);
      if (!result.authorizeUrl) {
        throw new Error('The provider did not return an authorization URL');
      }
      window.location.assign(result.authorizeUrl);
    } catch (error) {
      toast.error(describeError(error, t('socials.bindFailed')), { id: 'socials-bind' });
      setBusy(false);
    }
  }

  async function unbind(id: string) {
    setUnbinding(null);
    setBusy(true);
    try {
      await ucApi.socialDelete(id);
      toast.success(t('socials.unbound'), { id: 'socials-unbind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('socials.failed')), { id: 'socials-unbind' });
    } finally {
      setBusy(false);
    }
  }

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  return { socials, busy, unbinding, setUnbinding, loadFailed, bind, unbind, retry };
}
