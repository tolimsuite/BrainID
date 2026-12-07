import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  createProjectGrant,
  deleteProjectGrant,
  fetchProjectGrants,
  type ProjectGrant
} from '../../../../services/authorization-admin';

export function ProjectGrantsPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<ProjectGrant>
      embedded
      idPrefix="project-grants"
      title={t('authorization.projectGrants.title')}
      description={t('authorization.projectGrants.description')}
      columns={[
        { key: 'appId', label: t('appAdmin.app') },
        { key: 'orgId', label: t('authorization.userGrants.columns.org') },
        { key: 'roleId', label: t('authorization.userGrants.columns.role') }
      ]}
      fields={[
        { name: 'appId', label: t('appAdmin.app'), required: true },
        { name: 'orgId', label: t('authorization.userGrants.columns.org'), required: true },
        { name: 'roleId', label: t('authorization.userGrants.columns.role'), required: true }
      ]}
      fetchPage={(page, size) => fetchProjectGrants(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        createProjectGrant({
          appId: String(values.appId ?? ''),
          orgId: String(values.orgId ?? ''),
          roleId: String(values.roleId ?? '')
        })
      }
      deleteItem={(row) => deleteProjectGrant(row.id)}
    />
  );
}
