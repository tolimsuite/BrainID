import type { BindingRecordItem, BindingRecordPageResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { integrationsApi } from "../../../../lib/integrations";
import { optional } from "../../../logs/model";

export interface BindingFilters {
  provider: string;
  keyword: string;
  from: string;
  to: string;
}

export const EMPTY_BINDING_FILTERS: BindingFilters = {
  provider: "",
  keyword: "",
  from: "",
  to: ""
};

interface BindingsState {
  error: boolean;
  items: BindingRecordItem[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useBindings(
  filters: BindingFilters,
  page: number,
  size: number
): BindingsState {
  const [data, setData] = useState<BindingRecordPageResponse | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    integrationsApi
      .getIntegrationBindings({
        provider: optional(filters.provider),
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