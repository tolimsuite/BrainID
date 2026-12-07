import { useEffect, useState } from 'react';

import { fetchAbout, type AboutInfo } from '../../../../services/about';

export function useAbout() {
  const [about, setAbout] = useState<AboutInfo | null>(null);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);
    fetchAbout()
      .then((value) => {
        if (active) {
          setAbout(value);
        }
      })
      .catch(() => {
        if (active) {
          setFailed(true);
        }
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

  return {
    about,
    loading,
    failed,
    reload: () => setReloadNonce((value) => value + 1)
  };
}
