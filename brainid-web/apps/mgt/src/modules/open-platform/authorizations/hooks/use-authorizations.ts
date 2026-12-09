import type {
  AuthorizationRecordItem,
  AuthorizationRecordPageResponse,
  GetAuthorizationsGrantTypeEnum
} from "@brainid/api-client";
import { useEffect, useState } from "react";

import { openPlatformApi } from "../../../../lib/open-platform";
import { optional } from "../../../logs/model";

export interface AuthorizationFilters {
  applicationId: string;
  keyword: string;
  grantType: string;
  from: string;
  to: string;
}

export const EMPTY_AUTHORIZATION_FILTERS: AuthorizationFilters = {
  applicationId: "",
  keyword: "",
  grantType: "",
  from: "",
  to: ""
};

export const GRANT_TYPE_OPTIONS = [
  "authorization_code",
  "client_credentials",
  "refresh_token",
  "urn:ietf:params:oauth:grant-type:device_code"
];

interface AuthorizationsState {
  error: boolean;
  items: AuthorizationRecordItem[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useAuthorizations(
  filters: AuthorizationFilters,
  page: number,
  size: number
): AuthorizationsState & { data: AuthorizationRecordPageResponse | null } {
  const [data, setData] = useState<AuthorizationRecordPageResponse | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    openPlatformApi
      .getAuthorizations({
        applicationId: optional(filters.applicationId),
        keyword: optional(filters.keyword),
        grantType: optional(filters.grantType) as GetAuthorizationsGrantTypeEnum | undefined,
        from: optional(filters.from),
        to: optional(filters.to),
        page,
        size
      })
      .then((response) => {
        if (active) {
          setData(response.data);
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
  }, [filters, page, size, nonce]);

  return {
    data,
    error,
    items: data?.items ?? [],
    loading,
    reload: () => setNonce((value) => value + 1),
    total: Number(data?.total ?? 0)
  };
}