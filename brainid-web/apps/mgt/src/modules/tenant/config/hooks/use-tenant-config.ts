import type { TenantMemberView, TenantProfileResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { tenantsApi } from "../../../../lib/tenants";

interface TenantConfigState {
  error: boolean;
  loading: boolean;
  members: TenantMemberView[];
  profile: TenantProfileResponse | null;
  reload: () => void;
}

export function useTenantConfig(tenantId: string | null): TenantConfigState {
  const [profile, setProfile] = useState<TenantProfileResponse | null>(null);
  const [members, setMembers] = useState<TenantMemberView[]>([]);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    if (tenantId === null) {
      setProfile(null);
      setMembers([]);
      return;
    }
    const id = tenantId;
    let active = true;

    async function load() {
      setLoading(true);
      try {
        const [profileResponse, membersResponse] = await Promise.all([
          tenantsApi.getTenant({ id }),
          tenantsApi.getTenantMembers({ id })
        ]);
        if (active) {
          setProfile(profileResponse.data);
          setMembers(membersResponse.data);
          setError(false);
        }
      } catch {
        if (active) {
          setError(true);
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }

    void load();
    return () => {
      active = false;
    };
  }, [tenantId, nonce]);

  return {
    error,
    loading,
    members,
    profile,
    reload: () => setNonce((value) => value + 1)
  };
}