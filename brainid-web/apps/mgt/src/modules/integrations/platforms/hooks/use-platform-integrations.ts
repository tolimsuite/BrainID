import type { PlatformIntegrationView } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { integrationsApi } from "../../../../lib/integrations";

interface IntegrationsState {
  error: boolean;
  items: PlatformIntegrationView[];
  loading: boolean;
  reload: () => void;
}

export function usePlatformIntegrations(): IntegrationsState {
  const [items, setItems] = useState<PlatformIntegrationView[]>([]);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    integrationsApi
      .getPlatformIntegrations()
      .then((response) => {
        if (active) {
          setItems(response.data);
          setError(false);
        }
      })
      .catch(() => {
        if (active) {
          setError(true);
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
  }, [nonce]);

  return {
    error,
    items,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}