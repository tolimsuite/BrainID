import { SendIcon } from 'lucide-react';

import { Button, StatusBadge, toast } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { testWebhook, webhooks, type Webhook } from '../../../../services/audit';
import { describeError } from '../../../../utils/errors';

export function WebhooksPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<Webhook>
      embedded
      idPrefix="audit-webhooks"
      title={t('audit.webhooks.title')}
      description={t('audit.webhooks.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        { key: 'url', label: t('audit.webhooks.columns.url') },
        {
          key: 'eventTypes',
          label: t('audit.webhooks.columns.eventTypes'),
          render: (row) => (row.eventTypes?.length ? row.eventTypes.join(', ') : '—')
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
        { name: 'url', label: t('audit.webhooks.form.url'), required: true },
        {
          name: 'secret',
          label: t('audit.webhooks.form.secret'),
          type: 'password',
          required: true,
          help: t('audit.webhooks.form.secretHelp')
        },
        {
          name: 'eventTypes',
          label: t('audit.webhooks.form.eventTypes'),
          required: true,
          help: t('audit.webhooks.form.eventTypesHelp')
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
      fetchPage={(page, size) => webhooks.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        webhooks.create!({
          name: String(values.name ?? ''),
          url: String(values.url ?? ''),
          secret: String(values.secret ?? ''),
          eventTypes: String(values.eventTypes ?? '')
            .split(',')
            .map((type) => type.trim())
            .filter(Boolean),
          status: Number(values.status ?? 1)
        })
      }
      updateItem={(row, values) =>
        webhooks.update!(row.id, {
          name: String(values.name ?? ''),
          url: String(values.url ?? ''),
          secret: String(values.secret ?? ''),
          eventTypes: String(values.eventTypes ?? '')
            .split(',')
            .map((type) => type.trim())
            .filter(Boolean),
          status: Number(values.status ?? 1)
        })
      }
      deleteItem={(row) => webhooks.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              url: row.url,
              eventTypes: row.eventTypes?.join(', ') ?? '',
              status: String(row.status)
            }
          : { status: '1' }
      }
      extraRowActions={(row) => (
        <Button
          type="button"
          variant="ghost"
          size="icon-sm"
          aria-label={t('audit.webhooks.test')}
          onClick={() => {
            void testWebhook(row.id)
              .then((result) =>
                result.delivered
                  ? toast.success(t('audit.webhooks.testSuccess'), {
                      id: 'webhook-test'
                    })
                  : toast.error(result.error || t('audit.webhooks.testFailed'), {
                      id: 'webhook-test'
                    })
              )
              .catch((error) =>
                toast.error(describeError(error, t('audit.webhooks.testFailed')), {
                  id: 'webhook-test'
                })
              );
          }}
        >
          <SendIcon className="size-4" />
        </Button>
      )}
    />
  );
}
