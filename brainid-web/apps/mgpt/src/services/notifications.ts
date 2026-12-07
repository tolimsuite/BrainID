import { apiGet, apiPost, createCrudService, toPage, unwrapPayload, type ApiPage } from './http';

export interface NotificationTemplate {
  id: string;
  code: string;
  channel: string;
  locale: string;
  subject?: string;
  body: string;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface NotificationTemplateValues {
  code?: string;
  channel?: string;
  locale?: string;
  subject?: string;
  body?: string;
  status?: number;
}

export interface NotificationLog {
  id: string;
  channel: string;
  recipient: string;
  templateCode: string;
  status: string;
  error?: string;
  createdDate?: string;
}

export const notificationTemplates = createCrudService<
  NotificationTemplate,
  NotificationTemplateValues
>('/config/notification-templates');

export async function testNotificationTemplate(
  id: string,
  recipient: string,
  variables: Record<string, string> = {}
): Promise<NotificationLog> {
  return unwrapPayload<NotificationLog>(
    await apiPost<unknown>(`/config/notification-templates/${encodeURIComponent(id)}/test`, {
      recipient,
      variables
    })
  );
}

export async function fetchNotificationLogs(
  page = 1,
  size = 20
): Promise<ApiPage<NotificationLog>> {
  return toPage<NotificationLog>(
    await apiGet<unknown>('/config/notification-logs', { page, size })
  );
}
