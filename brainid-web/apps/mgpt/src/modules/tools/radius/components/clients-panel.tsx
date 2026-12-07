import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { radiusClients, type RadiusClient } from '../../../../services/radius';
import { formatDate } from '../../../../utils/date';

export function ClientsPanel() {
  const { t, locale } = useI18n();

  return (
    <CrudPage<RadiusClient>
      embedded
      idPrefix="radius-clients"
      title={t('radius.clients.title')}
      description={t('radius.clients.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        { key: 'cidr', label: t('radius.clients.columns.cidr') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={row.status === 1 ? 'success' : 'neutral'}>
              {row.status === 1 ? t('risk.status.active') : t('risk.status.disabled')}
            </StatusBadge>
          )
        },
        {
          key: 'createdDate',
          label: t('common.createdDate'),
          render: (row) => formatDate(row.createdDate, locale)
        }
      ]}
      fields={[
        { name: 'name', label: t('common.name'), required: true },
        { name: 'cidr', label: t('radius.clients.form.cidr'), required: true },
        {
          name: 'secret',
          label: t('radius.clients.form.secret'),
          type: 'password',
          help: t('radius.clients.form.secretHelp')
        },
        {
          name: 'status',
          label: t('common.status'),
          type: 'select',
          options: [
            { value: '1', label: t('risk.status.active') },
            { value: '2', label: t('risk.status.disabled') }
          ]
        }
      ]}
      fetchPage={(page, size) => radiusClients.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        radiusClients.create!({
          name: String(values.name ?? ''),
          cidr: String(values.cidr ?? ''),
          secret: String(values.secret ?? '') || undefined,
          status: Number(values.status ?? 1)
        })
      }
      updateItem={(row, values) =>
        radiusClients.update!(row.id, {
          name: String(values.name ?? ''),
          cidr: String(values.cidr ?? ''),
          secret: String(values.secret ?? '') || undefined,
          status: Number(values.status ?? 1)
        })
      }
      deleteItem={(row) => radiusClients.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              cidr: row.cidr,
              status: String(row.status)
            }
          : { status: '1' }
      }
    />
  );
}
