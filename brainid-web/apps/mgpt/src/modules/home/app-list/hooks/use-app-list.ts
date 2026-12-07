import { useEffect, useMemo, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { fetchApplicationOptions, type ApplicationSummary } from '../../../../services/app-admin';
import { describeError } from '../../../../utils/errors';

export function useAppList() {
  const { t } = useI18n();
  const [apps, setApps] = useState<ApplicationSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [keyword, setKeyword] = useState('');

  useEffect(() => {
    let active = true;
    fetchApplicationOptions()
      .then((rows) => {
        if (active) {
          setApps(rows);
        }
      })
      .catch((error) => {
        if (active) {
          toast.error(describeError(error, t('common.loadFailed')), {
            id: 'app-list-load'
          });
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
  }, [t]);

  const filtered = useMemo(() => {
    const term = keyword.trim().toLowerCase();
    if (!term) {
      return apps;
    }
    return apps.filter((app) =>
      [app.appName, app.protocol, app.id, app.description]
        .filter(Boolean)
        .some((value) => String(value).toLowerCase().includes(term))
    );
  }, [apps, keyword]);

  return { filtered, loading, keyword, setKeyword };
}
