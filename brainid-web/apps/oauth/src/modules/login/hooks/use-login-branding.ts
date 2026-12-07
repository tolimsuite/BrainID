import { useEffect, useState } from 'react';

import { loadLoginBranding, type LoginBranding } from '../../../utils/branding';

export function useLoginBranding(appId: string | undefined) {
  const [branding, setBranding] = useState<LoginBranding | null>(null);

  useEffect(() => {
    if (!appId) {
      setBranding(null);
      return undefined;
    }
    let cancelled = false;
    void loadLoginBranding(appId).then((value) => {
      if (!cancelled) {
        setBranding(value);
      }
    });
    return () => {
      cancelled = true;
    };
  }, [appId]);

  return branding;
}
