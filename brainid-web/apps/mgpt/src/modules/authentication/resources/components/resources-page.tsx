import type { ResourceView } from '@brainid/api-client';
import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { toPage, type ApiPage } from '../../../../services/http';
import {
  createResource,
  deleteResources,
  fetchResources,
  updateResource
} from '../../../../services/resources';

interface ResourceRow {
  id: string;
  resourceName?: string;
  resourceType?: string;
  appId?: string;
  appName?: string;
  permission?: string;
  status?: string;
  description?: string;
}

async function fetchResourcePage(page: number, size: number): Promise<ApiPage<ResourceRow>> {
  const result = await fetchResources({ pageNumber: page, pageSize: size });
  return toPage<ResourceRow>(result);
}

export function ResourcesPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('resources.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('resources.description')}</p>
      </header>

      <CrudPage<ResourceRow>
        idPrefix="resources"
        title={t('resources.title')}
        description={t('resources.description')}
        columns={[
          { key: 'resourceName', label: t('resources.columns.resourceName') },
          { key: 'resourceType', label: t('resources.columns.resourceType') },
          {
            key: 'app',
            label: t('resources.columns.app'),
            render: (row) => row.appName || row.appId || '—'
          },
          { key: 'permission', label: t('resources.columns.permission') },
          {
            key: 'status',
            label: t('common.status'),
            render: (row) => (
              <StatusBadge tone={row.status === '1' ? 'success' : 'neutral'}>
                {row.status === '1' ? t('risk.status.active') : t('risk.status.disabled')}
              </StatusBadge>
            )
          }
        ]}
        fields={[
          { name: 'id', label: 'ID', required: true, editDisabled: true },
          { name: 'resourceName', label: t('resources.columns.resourceName'), required: true },
          { name: 'resourceType', label: t('resources.columns.resourceType') },
          { name: 'appId', label: t('resources.columns.app'), required: true },
          { name: 'permission', label: t('resources.columns.permission') },
          { name: 'parentId', label: t('resources.form.parentId') },
          { name: 'resourceUrl', label: t('resources.form.resourceUrl') },
          { name: 'resourceAction', label: t('resources.form.resourceAction') },
          {
            name: 'status',
            label: t('common.status'),
            type: 'select',
            options: [
              { value: '1', label: t('risk.status.active') },
              { value: '0', label: t('risk.status.disabled') }
            ]
          },
          { name: 'description', label: t('common.description'), type: 'textarea' }
        ]}
        fetchPage={fetchResourcePage}
        rowKey={(row) => row.id}
        createItem={(values) => createResource(values as ResourceView)}
        updateItem={(row, values) => updateResource({ ...values, id: row.id } as ResourceView)}
        deleteItem={(row) => deleteResources([row.id])}
        toForm={(row) =>
          row
            ? {
                id: row.id,
                resourceName: row.resourceName,
                resourceType: row.resourceType,
                appId: row.appId,
                permission: row.permission,
                status: row.status ?? '1',
                description: row.description
              }
            : { status: '1' }
        }
      />
    </div>
  );
}
