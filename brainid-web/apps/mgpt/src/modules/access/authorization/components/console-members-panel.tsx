import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  createConsoleMember,
  deleteConsoleMember,
  fetchConsoleMembers,
  type ConsoleMember
} from '../../../../services/authorization-admin';
import { CONSOLE_ROLES } from '../model';

export function ConsoleMembersPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<ConsoleMember>
      embedded
      idPrefix="console-members"
      title={t('authorization.consoleMembers.title')}
      description={t('authorization.consoleMembers.description')}
      columns={[
        {
          key: 'username',
          label: t('authorization.consoleMembers.columns.user'),
          render: (row) => row.displayName || row.username || row.userId
        },
        {
          key: 'role',
          label: t('authorization.consoleMembers.columns.role'),
          render: (row) => <StatusBadge tone="info">{row.role}</StatusBadge>
        },
        { key: 'scopeId', label: t('authorization.consoleMembers.columns.scope') }
      ]}
      fields={[
        {
          name: 'userId',
          label: t('authorization.consoleMembers.form.userId'),
          required: true
        },
        {
          name: 'role',
          label: t('authorization.consoleMembers.columns.role'),
          type: 'select',
          required: true,
          options: CONSOLE_ROLES.map((role) => ({
            value: role,
            label: role
          }))
        },
        {
          name: 'scopeId',
          label: t('authorization.consoleMembers.columns.scope'),
          required: true
        }
      ]}
      fetchPage={(page, size) => fetchConsoleMembers(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        createConsoleMember({
          userId: String(values.userId ?? ''),
          role: String(values.role ?? ''),
          scopeId: String(values.scopeId ?? '')
        })
      }
      deleteItem={(row) => deleteConsoleMember(row)}
      deleteDescription={(row) =>
        t('authorization.consoleMembers.deleteDescription', {
          user: row.displayName || row.username || row.userId
        })
      }
    />
  );
}
