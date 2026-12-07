import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  decideAccessReviewItem,
  fetchAccessReviewItems,
  type AccessReview,
  type AccessReviewItem
} from '../../../../services/governance';
import { describeError } from '../../../../utils/errors';

export function useAccessReviewItems() {
  const { t } = useI18n();
  const [review, setReview] = useState<AccessReview | null>(null);
  const [items, setItems] = useState<AccessReviewItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [decidingId, setDecidingId] = useState<string | null>(null);

  useEffect(() => {
    if (!review) {
      return;
    }
    let active = true;
    setLoading(true);
    fetchAccessReviewItems(review.id)
      .then((result) => {
        if (active) {
          setItems(result.rows);
        }
      })
      .catch((error) => {
        if (active) {
          toast.error(describeError(error, t('common.loadFailed')), {
            id: 'access-review-items'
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
  }, [review, t]);

  function openItems(target: AccessReview) {
    setReview(target);
  }

  function closeItems() {
    setReview(null);
  }

  async function decide(item: AccessReviewItem, decision: 'APPROVE' | 'REVOKE') {
    if (!review || decidingId) {
      return;
    }
    setDecidingId(item.id);
    try {
      const updated = await decideAccessReviewItem(review.id, item.id, decision);
      setItems((current) => current.map((entry) => (entry.id === updated.id ? updated : entry)));
      toast.success(t('governance.decisionSaved'), { id: 'access-review-decision' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'access-review-decision'
      });
    } finally {
      setDecidingId(null);
    }
  }

  return { review, items, loading, decidingId, openItems, closeItems, decide };
}
