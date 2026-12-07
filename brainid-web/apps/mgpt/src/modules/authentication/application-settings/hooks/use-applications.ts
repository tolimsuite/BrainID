import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { fetchApplicationOptions, type ApplicationSummary } from '../../../../services/app-admin';
import { describeError } from '../../../../utils/errors';

export function useApplications() {
  const { t } = useI18n();
  const [apps, setApps] = useState<ApplicationSummary[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    fetchApplicationOptions()
      .then((rows) => {
        if (active) {
          setApps(rows);
        }
      })
      .catch((error) =>
        toast.error(describeError(error, t('common.loadFailed')), {
          id: 'application-options'
        })
      )
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [t]);

  return { apps, loading };
}
