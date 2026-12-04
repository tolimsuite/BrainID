import {
  SynchronizersApi,
  type PageResultSynchronizer,
  type Synchronizer,
  type SynchronizerQuery
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const synchronizersApi = new SynchronizersApi(undefined, '', authClient.http);

export async function fetchSynchronizers(
  query: SynchronizerQuery
): Promise<PageResultSynchronizer> {
  return unwrap(
    (await synchronizersApi.getConfigSynchronizersFetch({ query, currentUser: {} })).data
  );
}

export async function fetchSynchronizer(id: string): Promise<Synchronizer> {
  return unwrap(
    (await synchronizersApi.getConfigSynchronizersGetById({ id, currentUser: {} })).data
  );
}

export async function createSynchronizer(synchronizer: Synchronizer): Promise<void> {
  unwrap(
    (await synchronizersApi.postConfigSynchronizersAdd({ currentUser: {}, synchronizer })).data
  );
}

export async function updateSynchronizer(synchronizer: Synchronizer): Promise<void> {
  unwrap(
    (await synchronizersApi.putConfigSynchronizersUpdate({ currentUser: {}, synchronizer })).data
  );
}

export async function deleteSynchronizers(ids: string[]): Promise<void> {
  unwrap((await synchronizersApi.deleteConfigSynchronizersDelete({ ids, currentUser: {} })).data);
}

export async function runSynchronizer(id: string): Promise<void> {
  unwrap((await synchronizersApi.postConfigSynchronizersSynchr({ id, currentUser: {} })).data);
}
