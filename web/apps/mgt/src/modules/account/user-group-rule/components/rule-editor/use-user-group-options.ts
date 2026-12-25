import { useEffect, useState } from 'react';

import { fetchRuleUserGroupOptions } from '../../service';
import type { RuleUserGroupOption } from '../../service';

export function useUserGroupOptions(): RuleUserGroupOption[] {
  const [options, setOptions] = useState<RuleUserGroupOption[]>([]);

  useEffect(() => {
    let active = true;
    void fetchRuleUserGroupOptions()
      .then((result) => {
        if (active) {
          setOptions(result);
        }
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, []);

  return options;
}
