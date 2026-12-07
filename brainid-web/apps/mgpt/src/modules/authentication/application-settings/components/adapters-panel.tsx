import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  createAdapter,
  deleteAdapters,
  fetchAdapters,
  updateAdapter,
  type Adapter
} from '../../../../services/app-admin';

export function AdaptersPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<Adapter>
      embedded
      idPrefix="adapters"
      title={t('appAdmin.adapters.title')}
      description={t('appAdmin.adapters.description')}
      columns={[
        { key: 'id', label: 'ID' },
        { key: 'name', label: t('common.name') },
        { key: 'protocol', label: t('appAdmin.protocol') },
        { key: 'adapter', label: t('appAdmin.adapters.columns.adapter') }
      ]}
      fields={[
        { name: 'id', label: 'ID', required: true, editDisabled: true },
        { name: 'name', label: t('common.name'), required: true },
        { name: 'protocol', label: t('appAdmin.protocol') },
        { name: 'adapter', label: t('appAdmin.adapters.columns.adapter') },
        { name: 'description', label: t('common.description'), type: 'textarea' },
        { name: 'sortIndex', label: t('appAdmin.actions.form.sortIndex'), type: 'number' }
      ]}
      fetchPage={(page, size) => fetchAdapters(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        createAdapter({
          id: String(values.id ?? ''),
          name: String(values.name ?? ''),
          protocol: String(values.protocol ?? '') || undefined,
          adapter: String(values.adapter ?? '') || undefined,
          description: String(values.description ?? '') || undefined,
          sortIndex: values.sortIndex === undefined ? undefined : Number(values.sortIndex)
        })
      }
      updateItem={(row, values) =>
        updateAdapter({
          id: row.id,
          name: String(values.name ?? ''),
          protocol: String(values.protocol ?? '') || undefined,
          adapter: String(values.adapter ?? '') || undefined,
          description: String(values.description ?? '') || undefined,
          sortIndex: values.sortIndex === undefined ? undefined : Number(values.sortIndex)
        })
      }
      deleteItem={(row) => deleteAdapters([row.id])}
      toForm={(row) =>
        row
          ? {
              id: row.id,
              name: row.name,
              protocol: row.protocol,
              adapter: row.adapter,
              description: row.description,
              sortIndex: row.sortIndex === undefined ? undefined : String(row.sortIndex)
            }
          : {}
      }
    />
  );
}
