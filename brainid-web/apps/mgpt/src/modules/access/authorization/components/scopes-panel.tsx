import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  createScopePermission,
  deleteScopePermission,
  fetchScopePermissions,
  type ScopePermission
} from '../../../../services/authorization-admin';

export function ScopesPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<ScopePermission>
      embedded
      idPrefix="oauth-scopes"
      title={t('authorization.scopes.title')}
      description={t('authorization.scopes.description')}
      columns={[
        { key: 'appId', label: t('appAdmin.app') },
        { key: 'scope', label: t('authorization.scopes.columns.scope') },
        { key: 'resourceId', label: t('authorization.scopes.columns.resource') },
        { key: 'permissionCode', label: t('authorization.scopes.columns.permission') }
      ]}
      fields={[
        { name: 'appId', label: t('appAdmin.app'), required: true },
        { name: 'scope', label: t('authorization.scopes.columns.scope'), required: true },
        {
          name: 'resourceId',
          label: t('authorization.scopes.columns.resource'),
          required: true
        },
        {
          name: 'permissionCode',
          label: t('authorization.scopes.columns.permission'),
          required: true
        }
      ]}
      fetchPage={(page, size) => fetchScopePermissions(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        createScopePermission({
          appId: String(values.appId ?? ''),
          scope: String(values.scope ?? ''),
          resourceId: String(values.resourceId ?? ''),
          permissionCode: String(values.permissionCode ?? '')
        })
      }
      deleteItem={(row) => deleteScopePermission(row.id)}
    />
  );
}
