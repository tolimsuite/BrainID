import { useState } from 'react';

import { useI18n } from '../../../../i18n';
import { fetchJwks } from '../../../../services/signing-keys';
import { describeError } from '../../../../utils/errors';

export function useJwksDialog() {
  const { t } = useI18n();
  const [open, setOpen] = useState(false);
  const [purpose, setPurpose] = useState('oauth');
  const [content, setContent] = useState('');
  const [loading, setLoading] = useState(false);

  async function load(nextPurpose: string) {
    setLoading(true);
    try {
      const jwks = await fetchJwks(nextPurpose);
      setContent(JSON.stringify(jwks, null, 2));
    } catch (error) {
      setContent(describeError(error, t('common.loadFailed')));
    } finally {
      setLoading(false);
    }
  }

  function openDialog() {
    setOpen(true);
    void load(purpose);
  }

  function changePurpose(next: string) {
    setPurpose(next);
    void load(next);
  }

  function refresh() {
    void load(purpose);
  }

  return { open, purpose, content, loading, setOpen, openDialog, changePurpose, refresh };
}
