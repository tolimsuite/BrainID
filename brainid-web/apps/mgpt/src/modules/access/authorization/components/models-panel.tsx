import { CheckCircle2Icon } from 'lucide-react';

import { Button, StatusBadge, toast } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  policyModels,
  validatePolicyModel,
  type PolicyModel
} from '../../../../services/authorization-admin';
import { formatDate } from '../../../../utils/date';
import { describeError } from '../../../../utils/errors';
import { buildStatusOptions } from '../model';

export function ModelsPanel() {
  const { t, locale } = useI18n();

  return (
    <CrudPage<PolicyModel>
      embedded
      idPrefix="policy-models"
      title={t('authorization.models.title')}
      description={t('authorization.models.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={row.status === 1 ? 'success' : 'neutral'}>
              {row.status === 1 ? t('risk.status.active') : t('risk.status.disabled')}
            </StatusBadge>
          )
        },
        {
          key: 'isDefault',
          label: t('authorization.models.columns.default'),
          render: (row) => (row.isDefault ? t('common.yes') : t('common.no'))
        },
        {
          key: 'modifiedDate',
          label: t('common.modifiedDate'),
          render: (row) => formatDate(row.modifiedDate, locale)
        }
      ]}
      fields={[
        { name: 'name', label: t('common.name'), required: true },
        {
          name: 'modelText',
          label: t('authorization.models.form.modelText'),
          type: 'textarea',
          rows: 10,
          required: true
        },
        {
          name: 'status',
          label: t('common.status'),
          type: 'select',
          options: buildStatusOptions(t)
        },
        {
          name: 'isDefault',
          label: t('authorization.models.form.default'),
          type: 'checkbox'
        }
      ]}
      fetchPage={(page, size) => policyModels.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        policyModels.create!({
          name: String(values.name ?? ''),
          modelText: String(values.modelText ?? ''),
          status: Number(values.status ?? 0),
          isDefault: Boolean(values.isDefault)
        })
      }
      updateItem={(row, values) =>
        policyModels.update!(row.id, {
          name: String(values.name ?? ''),
          modelText: String(values.modelText ?? ''),
          status: Number(values.status ?? 0),
          isDefault: Boolean(values.isDefault)
        })
      }
      deleteItem={(row) => policyModels.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              modelText: row.modelText,
              status: String(row.status),
              isDefault: row.isDefault
            }
          : { status: '1', isDefault: false }
      }
      extraRowActions={(row) => (
        <Button
          type="button"
          variant="ghost"
          size="icon-sm"
          aria-label={t('authorization.models.validate')}
          onClick={() => {
            void validatePolicyModel(row.id)
              .then((result) =>
                result.valid
                  ? toast.success(t('authorization.models.valid'), {
                      id: 'policy-model-validate'
                    })
                  : toast.error(result.detail || t('authorization.models.invalid'), {
                      id: 'policy-model-validate'
                    })
              )
              .catch((error) =>
                toast.error(describeError(error, t('common.loadFailed')), {
                  id: 'policy-model-validate'
                })
              );
          }}
        >
          <CheckCircle2Icon className="size-4" />
        </Button>
      )}
    />
  );
}
