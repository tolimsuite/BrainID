import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  createUserGrant,
  deleteUserGrant,
  fetchUserGrants,
  type UserGrant
} from '../../../../services/authorization-admin';

export function UserGrantsPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<UserGrant>
      embedded
      idPrefix="user-grants"
      title={t('authorization.userGrants.title')}
      description={t('authorization.userGrants.description')}
      columns={[
        { key: 'userId', label: t('authorization.userGrants.columns.user') },
        { key: 'appId', label: t('appAdmin.app') },
        { key: 'roleId', label: t('authorization.userGrants.columns.role') },
        {
          key: 'orgId',
          label: t('authorization.userGrants.columns.org'),
          render: (row) => row.orgId || '—'
        }
      ]}
      fields={[
        { name: 'userId', label: t('authorization.userGrants.columns.user'), required: true },
        { name: 'appId', label: t('appAdmin.app'), required: true },
        { name: 'roleId', label: t('authorization.userGrants.columns.role'), required: true },
        { name: 'orgId', label: t('authorization.userGrants.columns.org') }
      ]}
      fetchPage={(page, size) => fetchUserGrants(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        createUserGrant({
          userId: String(values.userId ?? ''),
          appId: String(values.appId ?? ''),
          roleId: String(values.roleId ?? ''),
          orgId: String(values.orgId ?? '') || undefined
        })
      }
      deleteItem={(row) => deleteUserGrant(row.id)}
    />
  );
}
