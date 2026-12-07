import { apiGet, createCrudService, toPage, type ApiPage } from './http';

export interface RadiusClient {
  id: string;
  instId?: string;
  name: string;
  cidr: string;
  status: number;
  createdDate?: string;
}

export interface RadiusClientValues {
  name?: string;
  cidr?: string;
  secret?: string;
  status?: number;
}

export interface RadiusAccounting {
  id: string;
  sessionId: string;
  username: string;
  nasIp: string;
  nasPort: number;
  status: string;
  inputOctets: number;
  outputOctets: number;
  sessionTime: number;
  eventTime?: string;
  createdDate?: string;
}

export const radiusClients = createCrudService<RadiusClient, RadiusClientValues>('/radius/clients');

export async function fetchRadiusAccounting(
  page = 1,
  size = 20,
  filter: {
    sessionId?: string;
    username?: string;
    nasIp?: string;
    status?: string;
    from?: string;
    to?: string;
  } = {}
): Promise<ApiPage<RadiusAccounting>> {
  return toPage<RadiusAccounting>(
    await apiGet<unknown>('/radius/accounting', { page, size, ...filter })
  );
}
