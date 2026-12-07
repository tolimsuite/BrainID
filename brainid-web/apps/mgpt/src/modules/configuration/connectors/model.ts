import type { Connector } from '@brainid/api-client';

export const PAGE_SIZES = [10, 20, 50];

export const STATUS_ACTIVE = '1';
export const STATUS_DISABLED = '0';
export const STATUS_ALL = 'all';

export type FormState = {
  id?: string;
  connName: string;
  providerUrl: string;
  principal: string;
  credentials: string;
  filters: string;
  scheduler: string;
  justInTime: boolean;
  status: string;
  description: string;
};

export function emptyForm(): FormState {
  return {
    connName: '',
    providerUrl: '',
    principal: '',
    credentials: '',
    filters: '',
    scheduler: '',
    justInTime: true,
    status: STATUS_ACTIVE,
    description: ''
  };
}

export function toForm(connector: Connector): FormState {
  return {
    id: connector.id,
    connName: connector.connName ?? '',
    providerUrl: connector.providerUrl ?? '',
    principal: connector.principal ?? '',
    credentials: connector.credentials ?? '',
    filters: connector.filters ?? '',
    scheduler: connector.scheduler ?? '',
    justInTime: connector.justInTime === 1,
    status: connector.status === STATUS_DISABLED ? STATUS_DISABLED : STATUS_ACTIVE,
    description: connector.description ?? ''
  };
}

export function buildConnectorPayload(
  form: FormState,
  translate: (key: string) => string
): Connector {
  const connName = form.connName.trim();
  if (!connName) {
    throw new Error(translate('connectors.form.nameRequired'));
  }

  return {
    id: form.id,
    connName,
    providerUrl: form.providerUrl.trim() || undefined,
    principal: form.principal.trim() || undefined,
    credentials: form.credentials.trim() || undefined,
    filters: form.filters.trim() || undefined,
    scheduler: form.scheduler.trim() || undefined,
    justInTime: form.justInTime ? 1 : 0,
    status: form.status,
    description: form.description.trim() || undefined
  };
}
