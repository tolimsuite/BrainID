import type { MessageParams } from '@brainid/i18n';

import type { CrudFieldOption } from '../../../components/crud-page';

export const AUTHORIZATION_TABS = [
  'policies',
  'models',
  'adapters',
  'user-grants',
  'project-grants',
  'domains',
  'scopes',
  'console-members'
] as const;

export const CONSOLE_ROLES = ['INSTANCE_ADMIN', 'ORG_ADMIN', 'PROJECT_ADMIN'];

export function buildStatusOptions(
  t: (key: string, params?: MessageParams) => string
): CrudFieldOption[] {
  return [
    { value: '1', label: t('risk.status.active') },
    { value: '0', label: t('risk.status.disabled') }
  ];
}
