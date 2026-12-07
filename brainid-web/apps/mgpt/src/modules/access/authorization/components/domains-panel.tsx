import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { orgDomains, type OrgDomain } from '../../../../services/authorization-admin';
import { formatDate } from '../../../../utils/date';

export function DomainsPanel() {
  const { t, locale } = useI18n();

  return (
    <CrudPage<OrgDomain>
      embedded
      idPrefix="org-domains"
      title={t('authorization.domains.title')}
      description={t('authorization.domains.description')}
      columns={[
        { key: 'orgId', label: t('authorization.userGrants.columns.org') },
        { key: 'domain', label: t('authorization.domains.columns.domain') },
        {
          key: 'createdDate',
          label: t('common.createdDate'),
          render: (row) => formatDate(row.createdDate, locale)
        }
      ]}
      fields={[
        { name: 'orgId', label: t('authorization.userGrants.columns.org'), required: true },
        { name: 'domain', label: t('authorization.domains.columns.domain'), required: true }
      ]}
      fetchPage={(page, size) => orgDomains.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        orgDomains.create!({
          orgId: String(values.orgId ?? ''),
          domain: String(values.domain ?? '')
        })
      }
      deleteItem={(row) => orgDomains.remove!(row.id)}
    />
  );
}
