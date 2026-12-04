import {
  AccessControlApi,
  type AccessQuery,
  type AccessRequest,
  type ApiEnvelopePageResultAccessView,
  type PageResultAccessView
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const accessControlApi = new AccessControlApi(undefined, '', authClient.http);

function unwrapLegacyPage(
  envelope: ApiEnvelopePageResultAccessView | undefined
): PageResultAccessView {
  if (envelope?.data) {
    return envelope.data;
  }
  throw new Error(envelope?.message || 'Access request failed');
}

export async function fetchAppsInAccess(query: AccessQuery): Promise<PageResultAccessView> {
  return unwrapLegacyPage(
    (await accessControlApi.getAccessAccessAppsInGroupEndpoint({ query, currentUser: {} })).data
  );
}

export async function fetchAppsNotInAccess(query: AccessQuery): Promise<PageResultAccessView> {
  return unwrapLegacyPage(
    (await accessControlApi.getAccessAccessAppsNotInGroupEndpoint({ query, currentUser: {} })).data
  );
}

export async function addAccess(request: AccessRequest): Promise<void> {
  unwrap(
    (
      await accessControlApi.postAccessAccessAddEndpoint({
        currentUser: {},
        accessRequest: request
      })
    ).data
  );
}

export async function deleteAccess(ids: string[]): Promise<void> {
  unwrap((await accessControlApi.deleteAccessAccessDeleteEndpoint({ ids, currentUser: {} })).data);
}
