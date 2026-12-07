import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { sodRules, type SodRule } from '../../../../services/governance';
import { SOD_SEVERITIES, sodSeverityTone } from '../model';

export function SodRulesTab() {
  const { t } = useI18n();

  return (
    <CrudPage<SodRule>
      embedded
      idPrefix="sod-rules"
      title={t('governance.sodRules.title')}
      description={t('governance.sodRules.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        { key: 'roleA', label: t('governance.sodRules.columns.roleA') },
        { key: 'roleB', label: t('governance.sodRules.columns.roleB') },
        {
          key: 'severity',
          label: t('governance.sodRules.columns.severity'),
          render: (row) => (
            <StatusBadge tone={sodSeverityTone(row.severity)}>{row.severity}</StatusBadge>
          )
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
        { name: 'name', label: t('common.name'), required: true },
        { name: 'roleA', label: t('governance.sodRules.form.roleA'), required: true },
        { name: 'roleB', label: t('governance.sodRules.form.roleB'), required: true },
        {
          name: 'severity',
          label: t('governance.sodRules.form.severity'),
          type: 'select',
          required: true,
          options: SOD_SEVERITIES.map((severity) => ({
            value: severity,
            label: severity
          }))
        },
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
      fetchPage={(page, size) => sodRules.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        sodRules.create!({
          name: String(values.name ?? ''),
          roleA: String(values.roleA ?? ''),
          roleB: String(values.roleB ?? ''),
          severity: String(values.severity ?? ''),
          status: Number(values.status ?? 1)
        })
      }
      updateItem={(row, values) =>
        sodRules.update!(row.id, {
          name: String(values.name ?? ''),
          roleA: String(values.roleA ?? ''),
          roleB: String(values.roleB ?? ''),
          severity: String(values.severity ?? ''),
          status: Number(values.status ?? 1)
        })
      }
      deleteItem={(row) => sodRules.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              roleA: row.roleA,
              roleB: row.roleB,
              severity: row.severity,
              status: String(row.status)
            }
          : { severity: 'MEDIUM', status: '1' }
      }
    />
  );
}
