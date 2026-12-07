import { ShieldCheckIcon, TestTube2Icon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  createPolicy,
  deletePolicy,
  fetchPolicies,
  type Policy
} from '../../../../services/authorization-admin';

export function PoliciesPanel({
  onOpenInspect,
  onOpenEnforce
}: {
  onOpenInspect: () => void;
  onOpenEnforce: () => void;
}) {
  const { t } = useI18n();

  return (
    <CrudPage<Policy>
      embedded
      idPrefix="policies"
      title={t('authorization.policies.title')}
      description={t('authorization.policies.description')}
      toolbar={
        <>
          <Button type="button" variant="outline" size="sm" onClick={onOpenInspect}>
            <ShieldCheckIcon className="size-3.5" />
            {t('authorization.policies.inspect')}
          </Button>
          <Button type="button" variant="outline" size="sm" onClick={onOpenEnforce}>
            <TestTube2Icon className="size-3.5" />
            {t('authorization.policies.enforce')}
          </Button>
        </>
      }
      columns={[
        { key: 'ptype', label: t('authorization.policies.columns.ptype') },
        { key: 'v0', label: 'v0' },
        { key: 'v1', label: 'v1' },
        { key: 'v2', label: 'v2' },
        {
          key: 'conditionExpr',
          label: t('authorization.policies.columns.condition'),
          render: (row) => row.conditionExpr || '—'
        }
      ]}
      fields={[
        { name: 'ptype', label: t('authorization.policies.columns.ptype'), required: true },
        { name: 'v0', label: 'v0', required: true },
        { name: 'v1', label: 'v1', required: true },
        { name: 'v2', label: 'v2', required: true },
        { name: 'v3', label: 'v3' },
        { name: 'v4', label: 'v4' },
        { name: 'v5', label: 'v5' },
        {
          name: 'conditionExpr',
          label: t('authorization.policies.columns.condition'),
          type: 'textarea'
        }
      ]}
      fetchPage={(page, size) => fetchPolicies(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        createPolicy({
          ptype: String(values.ptype ?? ''),
          v0: String(values.v0 ?? ''),
          v1: String(values.v1 ?? ''),
          v2: String(values.v2 ?? ''),
          v3: String(values.v3 ?? '') || undefined,
          v4: String(values.v4 ?? '') || undefined,
          v5: String(values.v5 ?? '') || undefined,
          conditionExpr: String(values.conditionExpr ?? '') || undefined
        })
      }
      deleteItem={(row) => deletePolicy(row.id)}
    />
  );
}
