import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { policyAdapters, type PolicyAdapter } from '../../../../services/authorization-admin';
import { buildStatusOptions } from '../model';

export function AdaptersPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<PolicyAdapter>
      embedded
      idPrefix="policy-adapters"
      title={t('authorization.adapters.title')}
      description={t('authorization.adapters.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        { key: 'type', label: t('authorization.adapters.columns.type') },
        { key: 'tableName', label: t('authorization.adapters.columns.table') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={row.status === 1 ? 'success' : 'neutral'}>
              {row.status === 1 ? t('risk.status.active') : t('risk.status.disabled')}
            </StatusBadge>
          )
        }
      ]}
      fields={[
        { name: 'name', label: t('common.name'), required: true },
        { name: 'type', label: t('authorization.adapters.columns.type'), required: true },
        {
          name: 'tableName',
          label: t('authorization.adapters.columns.table'),
          required: true
        },
        {
          name: 'status',
          label: t('common.status'),
          type: 'select',
          options: buildStatusOptions(t)
        }
      ]}
      fetchPage={(page, size) => policyAdapters.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        policyAdapters.create!({
          name: String(values.name ?? ''),
          type: String(values.type ?? ''),
          tableName: String(values.tableName ?? ''),
          status: Number(values.status ?? 1)
        })
      }
      updateItem={(row, values) =>
        policyAdapters.update!(row.id, {
          name: String(values.name ?? ''),
          type: String(values.type ?? ''),
          tableName: String(values.tableName ?? ''),
          status: Number(values.status ?? 1)
        })
      }
      deleteItem={(row) => policyAdapters.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              type: row.type,
              tableName: row.tableName,
              status: String(row.status)
            }
          : { status: '1' }
      }
    />
  );
}
