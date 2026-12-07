import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { rateLimitRequest, rateLimits, type RateLimit } from '../../../../services/risk';
import { formatDate } from '../../../../utils/date';
import { riskStatusOptions } from '../model';
import { StatusCell } from './status-cell';

export function RateLimitsPanel() {
  const { t, locale } = useI18n();
  const statusOptions = riskStatusOptions(t);

  return (
    <CrudPage<RateLimit>
      embedded
      idPrefix="rate-limits"
      title={t('risk.rateLimits.title')}
      description={t('risk.rateLimits.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        {
          key: 'scope',
          label: t('risk.rateLimits.columns.scope'),
          render: (row) => <StatusBadge tone="info">{row.scope}</StatusBadge>
        },
        {
          key: 'limitCount',
          label: t('risk.rateLimits.columns.limit'),
          render: (row) => String(row.limitCount)
        },
        {
          key: 'windowSeconds',
          label: t('risk.rateLimits.columns.window'),
          render: (row) => String(row.windowSeconds)
        },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => <StatusCell status={row.status} />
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
          name: 'scope',
          label: t('risk.rateLimits.form.scope'),
          type: 'select',
          required: true,
          options: ['LOGIN', 'OTP', 'TOKEN', 'UC', 'OPENAPI', 'GLOBAL'].map((scope) => ({
            value: scope,
            label: scope
          }))
        },
        {
          name: 'limitCount',
          label: t('risk.rateLimits.form.limitCount'),
          type: 'number',
          required: true,
          min: 1
        },
        {
          name: 'windowSeconds',
          label: t('risk.rateLimits.form.windowSeconds'),
          type: 'number',
          required: true,
          min: 1
        },
        {
          name: 'status',
          label: t('common.status'),
          type: 'select',
          options: statusOptions
        }
      ]}
      fetchPage={(page, size) => rateLimits.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) => rateLimits.create!(rateLimitRequest(values))}
      updateItem={(row, values) => rateLimits.update!(row.id, rateLimitRequest(values))}
      deleteItem={(row) => rateLimits.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              scope: row.scope,
              limitCount: String(row.limitCount),
              windowSeconds: String(row.windowSeconds),
              status: String(row.status)
            }
          : { scope: 'LOGIN', limitCount: '60', windowSeconds: '60', status: '1' }
      }
    />
  );
}
