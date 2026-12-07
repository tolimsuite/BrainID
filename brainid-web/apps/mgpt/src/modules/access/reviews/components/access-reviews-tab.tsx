import { ListChecksIcon, LockIcon } from 'lucide-react';

import { Button, StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  createAccessReview,
  fetchAccessReviews,
  type AccessReview
} from '../../../../services/governance';
import { formatDate } from '../../../../utils/date';
import { reviewStatusTone } from '../model';

interface AccessReviewsTabProps {
  refreshKey: number;
  onOpenItems: (review: AccessReview) => void;
  onCloseReview: (review: AccessReview) => void;
}

export function AccessReviewsTab({
  refreshKey,
  onOpenItems,
  onCloseReview
}: AccessReviewsTabProps) {
  const { t, locale } = useI18n();

  return (
    <CrudPage<AccessReview>
      embedded
      idPrefix="access-reviews"
      refreshKey={refreshKey}
      title={t('governance.reviews.title')}
      description={t('governance.reviews.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={reviewStatusTone(row.status)}>{row.status}</StatusBadge>
          )
        },
        {
          key: 'dueDate',
          label: t('governance.reviews.columns.dueDate'),
          render: (row) => formatDate(row.dueDate, locale)
        },
        {
          key: 'createdDate',
          label: t('common.createdDate'),
          render: (row) => formatDate(row.createdDate, locale)
        }
      ]}
      fields={[
        { name: 'name', label: t('common.name'), required: true },
        {
          name: 'dueDate',
          label: t('governance.reviews.form.dueDate'),
          type: 'datetime'
        },
        {
          name: 'appId',
          label: t('governance.reviews.form.appId'),
          required: true
        },
        {
          name: 'roleIds',
          label: t('governance.reviews.form.roleIds'),
          required: true,
          help: t('governance.reviews.form.roleIdsHelp')
        }
      ]}
      fetchPage={(page, size) => fetchAccessReviews(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        createAccessReview({
          name: String(values.name ?? ''),
          appId: String(values.appId ?? ''),
          dueDate: values.dueDate ? new Date(String(values.dueDate)).toISOString() : undefined,
          roleIds: String(values.roleIds ?? '')
            .split(',')
            .map((id) => id.trim())
            .filter(Boolean)
        })
      }
      extraRowActions={(row) => (
        <>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('governance.reviews.items')}
            onClick={() => onOpenItems(row)}
          >
            <ListChecksIcon className="size-4" />
          </Button>
          {row.status !== 'CLOSED' ? (
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('governance.reviews.close')}
              onClick={() => onCloseReview(row)}
            >
              <LockIcon className="size-4" />
            </Button>
          ) : null}
        </>
      )}
    />
  );
}
