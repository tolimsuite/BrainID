import type {
  ExternalAuthorizationItem,
  ExternalAuthorizationPageResponse,
  GetIntegrationAuthorizationsOutcomeEnum
} from "@brainid/api-client";
import { useEffect, useState } from "react";

import { integrationsApi } from "../../../../lib/integrations";
import { optional } from "../../../logs/model";

export interface ExternalAuthorizationFilters {
  provider: "" | "feishu" | "dingtalk";
  outcome: "" | "success" | "failure";
  keyword: string;
  from: string;
  to: string;
}

export const EMPTY_EXTERNAL_AUTHORIZATION_FILTERS: ExternalAuthorizationFilters = {
  provider: "",
  outcome: "",
  keyword: "",
  from: "",
  to: ""
};

interface ExternalAuthorizationsState {
  error: boolean;
  items: ExternalAuthorizationItem[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useExternalAuthorizations(
  filters: ExternalAuthorizationFilters,
  page: number,
  size: number
): ExternalAuthorizationsState {
  const [data, setData] = useState<ExternalAuthorizationPageResponse | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    integrationsApi
      .getIntegrationAuthorizations({
        provider: optional(filters.provider),
        outcome: filters.outcome === ""
          ? undefined
          : (filters.outcome.toUpperCase() as GetIntegrationAuthorizationsOutcomeEnum),
        keyword: optional(filters.keyword),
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
    error,
    items: data?.items ?? [],
    loading,
    reload: () => setNonce((value) => value + 1),
    total: Number(data?.total ?? 0)
  };
}