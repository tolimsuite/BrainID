import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { quotaRequest, quotas, type Quota } from '../../../../services/risk';
import { formatDate } from '../../../../utils/date';
import { riskStatusOptions } from '../model';
import { StatusCell } from './status-cell';

export function QuotasPanel() {
  const { t, locale } = useI18n();
  const statusOptions = riskStatusOptions(t);

  return (
    <CrudPage<Quota>
      embedded
      idPrefix="quotas"
      title={t('risk.quotas.title')}
      description={t('risk.quotas.description')}
      columns={[
        { key: 'quotaKey', label: t('risk.quotas.columns.quotaKey') },
        {
          key: 'maxValue',
          label: t('risk.quotas.columns.maxValue'),
          render: (row) => String(row.maxValue)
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
        {
          name: 'quotaKey',
          label: t('risk.quotas.form.quotaKey'),
          required: true
        },
        {
          name: 'maxValue',
          label: t('risk.quotas.form.maxValue'),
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
      fetchPage={(page, size) => quotas.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) => quotas.create!(quotaRequest(values))}
      updateItem={(row, values) => quotas.update!(row.id, quotaRequest(values))}
      deleteItem={(row) => quotas.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              quotaKey: row.quotaKey,
              maxValue: String(row.maxValue),
              status: String(row.status)
            }
          : { status: '1' }
      }
    />
  );
}
