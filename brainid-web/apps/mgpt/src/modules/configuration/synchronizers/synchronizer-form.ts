import type { Synchronizer } from '@brainid/api-client';

export const STATUS_ACTIVE = '1';
export const STATUS_DISABLED = '0';

export type FormState = {
  id?: string;
  name: string;
  sourceType: string;
  service: string;
  scheduler: string;
  status: string;
  description: string;
  providerUrl: string;
  driverClass: string;
  principal: string;
  credentials: string;
  msadDomain: string;
  sslSwitch: boolean;
  trustStore: string;
  trustStorePassword: string;
  userBasedn: string;
  userFilters: string;
  orgBasedn: string;
  orgFilters: string;
};

export function emptyForm(): FormState {
  return {
    name: '',
    sourceType: 'LDAP',
    service: 'ldapSynchronizerService',
    scheduler: '',
    status: STATUS_ACTIVE,
    description: '',
    providerUrl: '',
    driverClass: '',
    principal: '',
    credentials: '',
    msadDomain: '',
    sslSwitch: false,
    trustStore: '',
    trustStorePassword: '',
    userBasedn: '',
    userFilters: '',
    orgBasedn: '',
    orgFilters: ''
  };
}

export function toForm(synchronizer: Synchronizer): FormState {
  return {
    id: synchronizer.id,
    name: synchronizer.name ?? '',
    sourceType: synchronizer.sourceType ?? 'LDAP',
    service: synchronizer.service ?? '',
    scheduler: synchronizer.scheduler ?? '',
    status: synchronizer.status === STATUS_DISABLED ? STATUS_DISABLED : STATUS_ACTIVE,
    description: synchronizer.description ?? '',
    providerUrl: synchronizer.providerUrl ?? '',
    driverClass: synchronizer.driverClass ?? '',
    principal: synchronizer.principal ?? '',
    credentials: synchronizer.credentials ?? '',
    msadDomain: synchronizer.msadDomain ?? '',
    sslSwitch: synchronizer.sslSwitch === '1',
    trustStore: synchronizer.trustStore ?? '',
    trustStorePassword: synchronizer.trustStorePassword ?? '',
    userBasedn: synchronizer.userBasedn ?? '',
    userFilters: synchronizer.userFilters ?? '',
    orgBasedn: synchronizer.orgBasedn ?? '',
    orgFilters: synchronizer.orgFilters ?? ''
  };
}
