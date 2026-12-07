import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { actionHooks, type ActionHook } from '../../../../services/app-admin';

export function ActionsPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<ActionHook>
      embedded
      idPrefix="actions"
      title={t('appAdmin.actions.title')}
      description={t('appAdmin.actions.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        { key: 'hookType', label: t('appAdmin.actions.columns.hookType') },
        { key: 'appId', label: t('appAdmin.app') },
        {
          key: 'enabled',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={row.enabled ? 'success' : 'neutral'}>
              {row.enabled ? t('risk.status.active') : t('risk.status.disabled')}
            </StatusBadge>
          )
        }
      ]}
      fields={[
        { name: 'appId', label: t('appAdmin.app') },
        { name: 'name', label: t('common.name'), required: true },
        { name: 'hookType', label: t('appAdmin.actions.form.hookType'), required: true },
        {
          name: 'expression',
          label: t('appAdmin.actions.form.expression'),
          type: 'textarea'
        },
        { name: 'endpoint', label: t('appAdmin.actions.form.endpoint') },
        { name: 'secret', label: t('appAdmin.actions.form.secret'), type: 'password' },
        { name: 'sortIndex', label: t('appAdmin.actions.form.sortIndex'), type: 'number' },
        { name: 'enabled', label: t('appAdmin.actions.form.enabled'), type: 'checkbox' }
      ]}
      fetchPage={(page, size) => actionHooks.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        actionHooks.create!({
          appId: String(values.appId ?? '') || undefined,
          name: String(values.name ?? ''),
          hookType: String(values.hookType ?? ''),
          expression: String(values.expression ?? '') || undefined,
          endpoint: String(values.endpoint ?? '') || undefined,
          secret: String(values.secret ?? '') || undefined,
          sortIndex: values.sortIndex === undefined ? undefined : Number(values.sortIndex),
          enabled: Boolean(values.enabled)
        })
      }
      updateItem={(row, values) =>
        actionHooks.update!(row.id, {
          appId: String(values.appId ?? '') || undefined,
          name: String(values.name ?? ''),
          hookType: String(values.hookType ?? ''),
          expression: String(values.expression ?? '') || undefined,
          endpoint: String(values.endpoint ?? '') || undefined,
          secret: String(values.secret ?? '') || undefined,
          sortIndex: values.sortIndex === undefined ? undefined : Number(values.sortIndex),
          enabled: Boolean(values.enabled)
        })
      }
      deleteItem={(row) => actionHooks.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              appId: row.appId,
              name: row.name,
              hookType: row.hookType,
              expression: row.expression,
              endpoint: row.endpoint,
              sortIndex: row.sortIndex === undefined ? undefined : String(row.sortIndex),
              enabled: row.enabled
            }
          : { enabled: true }
      }
    />
  );
}
