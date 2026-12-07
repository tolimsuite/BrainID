import type { ApplicationDto } from '@brainid/api-client';

import { buildApplicationPayload, type ApplicationFormState } from './application-payload';

export { buildApplicationPayload };
export type { ApplicationFormState };

export const PAGE_SIZES = [10, 20, 50];
export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 4;
export const STATUS_ALL = 'all';
export const DEFAULT_PROTOCOL = 'Basic';

export const PROTOCOLS = [
  { value: 'Basic', labelKey: 'applications.protocols.basic' },
  { value: 'OAuth_v2.0', labelKey: 'applications.protocols.oauth20' },
  { value: 'OAuth_v2.1', labelKey: 'applications.protocols.oauth21' },
  { value: 'OpenID_Connect_v1.0', labelKey: 'applications.protocols.oidc' },
  { value: 'SAML_v2.0', labelKey: 'applications.protocols.saml20' },
  { value: 'CAS', labelKey: 'applications.protocols.cas' },
  { value: 'JWT', labelKey: 'applications.protocols.jwt' },
  { value: 'Token_Based', labelKey: 'applications.protocols.tokenBased' },
  { value: 'Form_Based', labelKey: 'applications.protocols.formBased' },
  { value: 'Extended_API', labelKey: 'applications.protocols.extendedApi' }
] as const;

export type FormState = ApplicationFormState;

export function emptyForm(): FormState {
  return {
    appName: '',
    loginUrl: '',
    category: '',
    protocol: DEFAULT_PROTOCOL,
    vendor: '',
    vendorUrl: '',
    description: '',
    status: String(STATUS_ACTIVE)
  };
}

export function toForm(application: ApplicationDto): FormState {
  return {
    id: application.id,
    appName: application.appName ?? '',
    loginUrl: application.loginUrl ?? '',
    category: application.category ?? '',
    protocol: application.protocol || DEFAULT_PROTOCOL,
    vendor: application.vendor ?? '',
    vendorUrl: application.vendorUrl ?? '',
    description: application.description ?? '',
    status: String(application.status ?? STATUS_ACTIVE)
  };
}

export function protocolLabel(protocol: string | undefined, t: (key: string) => string): string {
  const known = PROTOCOLS.find((item) => item.value === protocol);
  return known ? t(known.labelKey) : protocol || '—';
}
