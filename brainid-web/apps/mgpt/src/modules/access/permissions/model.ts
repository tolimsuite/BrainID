import type { ResourceView } from '@brainid/api-client';

export const PAGE_SIZES = [10, 20, 50];

export const STATUS_ACTIVE = '1';
export const STATUS_DISABLED = '4';
export const TYPE_ALL = 'all';

export const RESOURCE_TYPES = [
  { value: 'API', labelKey: 'permissions.types.api' },
  { value: 'MENU', labelKey: 'permissions.types.menu' },
  { value: 'BUTTON', labelKey: 'permissions.types.button' },
  { value: 'DATASET', labelKey: 'permissions.types.dataset' }
] as const;

export type FormState = {
  id?: string;
  appId: string;
  appName: string;
  resourceName: string;
  permission: string;
  resourceType: string;
  resourceUrl: string;
  resourceAction: string;
  parentId: string;
  parentName: string;
  description: string;
  status: string;
};

export function emptyForm(appId = '', appName = ''): FormState {
  return {
    appId,
    appName,
    resourceName: '',
    permission: '',
    resourceType: 'API',
    resourceUrl: '',
    resourceAction: '',
    parentId: '',
    parentName: '',
    description: '',
    status: STATUS_ACTIVE
  };
}

export function toForm(resource: ResourceView, appId: string, appName: string): FormState {
  return {
    id: resource.id,
    appId: resource.appId ?? appId,
    appName: resource.appName ?? appName,
    resourceName: resource.resourceName ?? '',
    permission: resource.permission ?? '',
    resourceType: resource.resourceType ?? 'API',
    resourceUrl: resource.resourceUrl ?? '',
    resourceAction: resource.resourceAction ?? '',
    parentId: resource.parentId ?? '',
    parentName: resource.parentName ?? '',
    description: resource.description ?? '',
    status: resource.status ?? STATUS_ACTIVE
  };
}
