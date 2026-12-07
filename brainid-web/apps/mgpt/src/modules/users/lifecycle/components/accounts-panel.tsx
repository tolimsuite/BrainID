import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  accountValues,
  createAccount,
  deleteAccounts,
  fetchAccounts,
  updateAccount,
  type LifecycleAccount
} from '../../../../services/lifecycle';

export function AccountsPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<LifecycleAccount>
      embedded
      idPrefix="accounts"
      title={t('lifecycle.accounts.title')}
      description={t('lifecycle.accounts.description')}
      columns={[
        {
          key: 'username',
          label: t('lifecycle.accounts.columns.username'),
          render: (row) => row.username || row.userId
        },
        {
          key: 'displayName',
          label: t('lifecycle.accounts.columns.displayName'),
          render: (row) => row.displayName || '—'
        },
        {
          key: 'app',
          label: t('lifecycle.accounts.columns.app'),
          render: (row) => row.appName || row.appId
        },
        {
          key: 'relatedUsername',
          label: t('lifecycle.accounts.columns.relatedUsername'),
          render: (row) => row.relatedUsername || '—'
        },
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
        { name: 'userId', label: t('lifecycle.accounts.form.userId'), required: true },
        { name: 'username', label: t('lifecycle.accounts.form.username') },
        { name: 'displayName', label: t('lifecycle.accounts.form.displayName') },
        { name: 'appId', label: t('lifecycle.accounts.form.appId'), required: true },
        {
          name: 'relatedUsername',
          label: t('lifecycle.accounts.form.relatedUsername'),
          required: true
        },
        {
          name: 'relatedPassword',
          label: t('lifecycle.accounts.form.relatedPassword'),
          type: 'password'
        },
        { name: 'createType', label: t('lifecycle.accounts.form.createType') },
        { name: 'strategyId', label: t('lifecycle.accounts.form.strategyId') },
        {
          name: 'status',
          label: t('common.status'),
          type: 'select',
          options: [
            { value: '1', label: t('risk.status.active') },
            { value: '0', label: t('risk.status.disabled') }
          ]
        }
      ]}
      fetchPage={(page, size) => fetchAccounts(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) => createAccount(accountValues(values))}
      updateItem={(row, values) => updateAccount({ ...accountValues(values), id: row.id })}
      deleteItem={(row) => deleteAccounts([row.id])}
      toForm={(row) =>
        row
          ? {
              userId: row.userId,
              username: row.username,
              displayName: row.displayName,
              appId: row.appId,
              relatedUsername: row.relatedUsername,
              createType: row.createType,
              strategyId: row.strategyId,
              status: String(row.status ?? 1)
            }
          : { status: '1' }
      }
    />
  );
}
