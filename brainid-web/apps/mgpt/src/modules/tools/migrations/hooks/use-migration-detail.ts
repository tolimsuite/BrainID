import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { fetchMigrationJob, type MigrationJobDetailView } from '../../../../services/migrations';
import { describeError } from '../../../../utils/errors';

export function useMigrationDetail() {
  const { t } = useI18n();
  const [jobId, setJobId] = useState<string | null>(null);
  const [detail, setDetail] = useState<MigrationJobDetailView | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!jobId) {
      setDetail(null);
      return;
    }
    let active = true;
    setLoading(true);
    fetchMigrationJob(jobId)
      .then((result) => {
        if (active) {
          setDetail(result);
        }
      })
      .catch((error) => {
        if (active) {
          setJobId(null);
          toast.error(describeError(error, t('migrations.detail.loadFailed')), {
            id: 'migration-detail'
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
  }, [jobId, t]);

  function openDetail(id: string, initial: MigrationJobDetailView | null = null) {
    setDetail(initial);
    setJobId(id);
  }

  function closeDetail() {
    setJobId(null);
  }

  return { jobId, detail, loading, openDetail, closeDetail };
}
