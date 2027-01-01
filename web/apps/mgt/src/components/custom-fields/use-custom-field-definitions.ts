import { apiClient } from '@brainid/api-client';
import type { CustomFieldResult } from '@brainid/api-client';
import { useEffect, useState } from 'react';

import type { CustomFieldScope } from './types';

export interface CustomFieldDefinitionsState {
  definitions: CustomFieldResult[];
  loading: boolean;
}

export function useCustomFieldDefinitions(
  scope: CustomFieldScope,
  enabledOnly = true,
  enabled = true
): CustomFieldDefinitionsState {
  const [definitions, setDefinitions] = useState<CustomFieldResult[]>([]);
  const [loading, setLoading] = useState(enabled);

  useEffect(() => {
    if (!enabled) {
      setDefinitions([]);
      setLoading(false);
      return undefined;
    }
    let active = true;
    setLoading(true);
    const load = async (): Promise<void> => {
      try {
        const { data } = await apiClient.customField.mgtCustomFieldGetCustomFieldList({
          current: 1,
          pageSize: 200,
          scope,
          enabled: enabledOnly ? true : undefined
        });
        if (!active) {
          return;
        }
        setDefinitions(data.success && data.result?.list ? data.result.list : []);
      } catch {
        if (active) {
          setDefinitions([]);
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };
    void load();
    return () => {
      active = false;
    };
  }, [scope, enabledOnly, enabled]);

  return { definitions, loading };
}
