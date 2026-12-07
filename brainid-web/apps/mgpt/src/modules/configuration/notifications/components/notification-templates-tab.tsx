import { SendIcon } from 'lucide-react';

import { Button, StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  notificationTemplates,
  type NotificationTemplate
} from '../../../../services/notifications';

interface NotificationTemplatesTabProps {
  onTest: (row: NotificationTemplate) => void;
}

export function NotificationTemplatesTab({ onTest }: NotificationTemplatesTabProps) {
  const { t } = useI18n();

  return (
    <CrudPage<NotificationTemplate>
      embedded
      idPrefix="notification-templates"
      title={t('notifications.templates.title')}
      description={t('notifications.templates.description')}
      columns={[
        { key: 'code', label: t('notifications.templates.columns.code') },
        {
          key: 'channel',
          label: t('notifications.templates.columns.channel'),
          render: (row) => <StatusBadge tone="info">{row.channel}</StatusBadge>
        },
        { key: 'locale', label: t('notifications.templates.columns.locale') },
        { key: 'subject', label: t('notifications.templates.columns.subject') },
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
        { name: 'code', label: t('notifications.templates.form.code'), required: true },
        {
          name: 'channel',
          label: t('notifications.templates.form.channel'),
          type: 'select',
          required: true,
          options: ['EMAIL', 'SMS'].map((channel) => ({
            value: channel,
            label: channel
          }))
        },
        {
          name: 'locale',
          label: t('notifications.templates.form.locale'),
          type: 'select',
          required: true,
          options: ['en', 'zh-CN'].map((localeCode) => ({
            value: localeCode,
            label: localeCode
          }))
        },
        { name: 'subject', label: t('notifications.templates.form.subject') },
        {
          name: 'body',
          label: t('notifications.templates.form.body'),
          type: 'textarea',
          rows: 8,
          required: true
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
      fetchPage={(page, size) => notificationTemplates.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        notificationTemplates.create!({
          code: String(values.code ?? ''),
          channel: String(values.channel ?? ''),
          locale: String(values.locale ?? ''),
          subject: String(values.subject ?? '') || undefined,
          body: String(values.body ?? ''),
          status: Number(values.status ?? 1)
        })
      }
      updateItem={(row, values) =>
        notificationTemplates.update!(row.id, {
          code: String(values.code ?? ''),
          channel: String(values.channel ?? ''),
          locale: String(values.locale ?? ''),
          subject: String(values.subject ?? '') || undefined,
          body: String(values.body ?? ''),
          status: Number(values.status ?? 1)
        })
      }
      deleteItem={(row) => notificationTemplates.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              code: row.code,
              channel: row.channel,
              locale: row.locale,
              subject: row.subject,
              body: row.body,
              status: String(row.status)
            }
          : { channel: 'EMAIL', locale: 'en', status: '1' }
      }
      extraRowActions={(row) => (
        <Button
          type="button"
          variant="ghost"
          size="icon-sm"
          aria-label={t('notifications.templates.test')}
          onClick={() => onTest(row)}
        >
          <SendIcon className="size-4" />
        </Button>
      )}
    />
  );
}
