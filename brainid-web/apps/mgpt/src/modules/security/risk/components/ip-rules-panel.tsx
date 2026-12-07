import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { ipRuleRequest, ipRules, type IpRule } from '../../../../services/risk';
import { formatDate } from '../../../../utils/date';
import { riskStatusOptions } from '../model';
import { StatusCell } from './status-cell';

export function IpRulesPanel() {
  const { t, locale } = useI18n();
  const statusOptions = riskStatusOptions(t);

  return (
    <CrudPage<IpRule>
      embedded
      idPrefix="ip-rules"
      title={t('risk.ipRules.title')}
      description={t('risk.ipRules.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        {
          key: 'ruleType',
          label: t('risk.ipRules.columns.ruleType'),
          render: (row) => (
            <StatusBadge tone={row.ruleType === 'ALLOW' ? 'success' : 'danger'}>
              {row.ruleType}
            </StatusBadge>
          )
        },
        { key: 'cidr', label: t('risk.ipRules.columns.cidr') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => <StatusCell status={row.status} />
        },
        {
          key: 'createdDate',
          label: t('common.createdDate'),
          render: (row) => formatDate(row.createdDate, locale)
        }
      ]}
      fields={[
        { name: 'name', label: t('common.name'), required: true },
        {
          name: 'ruleType',
          label: t('risk.ipRules.form.ruleType'),
          type: 'select',
          required: true,
          options: [
            { value: 'ALLOW', label: t('risk.ipRules.form.allow') },
            { value: 'DENY', label: t('risk.ipRules.form.deny') }
          ]
        },
        { name: 'cidr', label: t('risk.ipRules.form.cidr'), required: true },
        {
          name: 'status',
          label: t('common.status'),
          type: 'select',
          options: statusOptions
        },
        { name: 'description', label: t('common.description'), type: 'textarea' }
      ]}
      fetchPage={(page, size) => ipRules.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) => ipRules.create!(ipRuleRequest(values))}
      updateItem={(row, values) => ipRules.update!(row.id, ipRuleRequest(values))}
      deleteItem={(row) => ipRules.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              ruleType: row.ruleType,
              cidr: row.cidr,
              status: String(row.status),
              description: row.description
            }
          : { ruleType: 'ALLOW', status: '1' }
      }
    />
  );
}
