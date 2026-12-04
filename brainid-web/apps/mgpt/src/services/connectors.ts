import {
  ConnectorsApi,
  type Connector,
  type ConnectorQuery,
  type PageResultConnector
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const connectorsApi = new ConnectorsApi(undefined, '', authClient.http);

export async function fetchConnectors(query: ConnectorQuery): Promise<PageResultConnector> {
  return unwrap((await connectorsApi.getConfigConnectorsFetch({ query, currentUser: {} })).data);
}

export async function fetchConnector(id: string): Promise<Connector> {
  return unwrap((await connectorsApi.getConfigConnectorsGetById({ id, currentUser: {} })).data);
}

export async function createConnector(connector: Connector): Promise<void> {
  unwrap((await connectorsApi.postConfigConnectorsAdd({ currentUser: {}, connector })).data);
}

export async function updateConnector(connector: Connector): Promise<void> {
  unwrap((await connectorsApi.putConfigConnectorsUpdate({ currentUser: {}, connector })).data);
}

export async function deleteConnectors(ids: string[]): Promise<void> {
  unwrap((await connectorsApi.deleteConfigConnectorsDelete({ ids, currentUser: {} })).data);
}
