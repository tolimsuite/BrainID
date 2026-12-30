import { useEffect, useMemo, useState } from 'react';

import { collectPositionIds } from '../../rule';
import type { RuleGroup } from '../../rule';
import { fetchRulePositionOptions } from '../../service';

export function usePositionNames(rule: RuleGroup): Record<string, string> {
  const ids = useMemo(() => collectPositionIds(rule), [rule]);
  const key = ids.join('|');
  const [names, setNames] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!key) {
      return;
    }
    let active = true;
    void fetchRulePositionOptions()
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
