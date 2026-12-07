import { useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { closeAccessReview, type AccessReview } from '../../../../services/governance';
import { describeError } from '../../../../utils/errors';

export function useAccessReviews() {
  const { t } = useI18n();
  const [refreshKey, setRefreshKey] = useState(0);

  async function close(review: AccessReview) {
    try {
      await closeAccessReview(review.id);
      toast.success(t('governance.reviewClosed'), { id: 'access-review-close' });
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'access-review-close'
      });
    }
  }

  return { refreshKey, close };
}
