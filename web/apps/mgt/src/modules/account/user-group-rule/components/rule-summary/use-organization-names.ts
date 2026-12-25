import { useEffect, useMemo, useState } from 'react';

import { getOrganization } from '../../../user-list/requests';
import { collectOrganizationIds } from '../../rule';
import type { RuleGroup } from '../../rule';

export function useOrganizationNames(rule: RuleGroup): Record<string, string> {
  const ids = useMemo(() => collectOrganizationIds(rule), [rule]);
  const key = ids.join('|');
  const [names, setNames] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!key) {
      return;
    }
    let active = true;
    void Promise.allSettled(ids.map((id) => getOrganization(id))).then((results) => {
      if (!active) {
        return;
      }
      const resolved: Record<string, string> = {};
      results.forEach((result, index) => {
        if (result.status === 'fulfilled' && result.value?.name) {
          resolved[ids[index]] = result.value.name;
        }
      });
      setNames((current) => ({ ...current, ...resolved }));
    });
    return () => {
      active = false;
    };
  }, [key]);

  return names;
}
