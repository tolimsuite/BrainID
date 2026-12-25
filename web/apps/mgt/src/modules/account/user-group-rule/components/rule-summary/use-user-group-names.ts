import { useEffect, useMemo, useState } from 'react';

import { collectUserGroupIds } from '../../rule';
import type { RuleGroup } from '../../rule';
import { fetchRuleUserGroupOptions } from '../../service';

export function useUserGroupNames(rule: RuleGroup): Record<string, string> {
  const ids = useMemo(() => collectUserGroupIds(rule), [rule]);
  const key = ids.join('|');
  const [names, setNames] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!key) {
      return;
    }
    let active = true;
    void fetchRuleUserGroupOptions()
      .then((options) => {
        if (!active) {
          return;
        }
        const wanted = new Set(ids);
        const resolved: Record<string, string> = {};
        for (const option of options) {
          if (wanted.has(option.id)) {
            resolved[option.id] = option.name;
          }
        }
        setNames((current) => ({ ...current, ...resolved }));
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, [key]);

  return names;
}
