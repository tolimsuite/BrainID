import type { OrganizationNode } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { organizationsApi } from "../../../lib/organizations";

interface OrganizationTreeState {
  error: boolean;
  loading: boolean;
  reload: () => void;
  tree: OrganizationNode[];
}

export function useOrganizationTree(): OrganizationTreeState {
  const [tree, setTree] = useState<OrganizationNode[]>([]);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    organizationsApi
      .getOrganizations({})
      .then((response) => {
        if (active) {
          setTree(response.data.items);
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
    loading,
    reload: () => setNonce((value) => value + 1),
    tree
  };
}