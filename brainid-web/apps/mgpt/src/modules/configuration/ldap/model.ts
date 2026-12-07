import type { LdapContext } from '@brainid/api-client';

export const STATUS_ACTIVE = '1';
export const STATUS_DISABLED = '0';

export const PRODUCT_OPTIONS = [
  { value: 'StandardLDAP', labelKey: 'ldap.products.standardLdap' },
  { value: 'OpenLDAP', labelKey: 'ldap.products.openLdap' },
  { value: 'ActiveDirectory', labelKey: 'ldap.products.activeDirectory' }
] as const;

export type LdapForm = {
  product: string;
  status: string;
  providerUrl: string;
  principal: string;
  credentials: string;
  basedn: string;
  filters: string;
  msadDomain: string;
  accountMapping: string;
  sslSwitch: boolean;
  trustStore: string;
  trustStorePassword: string;
  description: string;
};

export type LdapFormChange = <K extends keyof LdapForm>(key: K, value: LdapForm[K]) => void;

export function emptyLdapForm(): LdapForm {
  return {
    product: 'StandardLDAP',
    status: STATUS_ACTIVE,
    providerUrl: '',
    principal: '',
    credentials: '',
    basedn: '',
    filters: '',
    msadDomain: '',
    accountMapping: 'YES',
    sslSwitch: false,
    trustStore: '',
    trustStorePassword: '',
    description: ''
  };
}

export function toLdapForm(context: LdapContext): LdapForm {
  return {
    product: context.product || 'StandardLDAP',
    status: String(context.status === 0 ? STATUS_DISABLED : STATUS_ACTIVE),
    providerUrl: context.providerUrl ?? '',
    principal: context.principal ?? '',
    credentials: context.credentials ?? '',
    basedn: context.basedn ?? '',
    filters: context.filters ?? '',
    msadDomain: context.msadDomain ?? '',
    accountMapping: context.accountMapping === 'NO' ? 'NO' : 'YES',
    sslSwitch: context.sslSwitch === 'YES' || context.sslSwitch === 'true',
    trustStore: context.trustStore ?? '',
    trustStorePassword: context.trustStorePassword ?? '',
    description: context.description ?? ''
  };
}

export function buildLdapRequest(form: LdapForm, t: (key: string) => string): LdapContext {
  const providerUrl = form.providerUrl.trim();
  if (!providerUrl) {
    throw new Error(t('ldap.form.providerUrlRequired'));
  }
  const principal = form.principal.trim();
  if (!principal) {
    throw new Error(t('ldap.form.principalRequired'));
  }
  const credentials = form.credentials.trim();
  if (!credentials) {
    throw new Error(t('ldap.form.credentialsRequired'));
  }
  const basedn = form.basedn.trim();
  if (form.product !== 'ActiveDirectory' && !basedn) {
    throw new Error(t('ldap.form.basednRequired'));
  }
  const msadDomain = form.msadDomain.trim();
  if (form.product === 'ActiveDirectory' && !msadDomain) {
    throw new Error(t('ldap.form.msadDomainRequired'));
  }

  return {
    product: form.product,
    status: Number(form.status),
    providerUrl,
    principal,
    credentials,
    basedn: basedn || undefined,
    filters: form.filters.trim() || undefined,
    msadDomain: msadDomain || undefined,
    accountMapping: form.accountMapping,
    sslSwitch: form.sslSwitch ? 'YES' : 'NO',
    trustStore: form.trustStore.trim() || undefined,
    trustStorePassword: form.trustStorePassword.trim() || undefined,
    description: form.description.trim() || undefined
  };
}
