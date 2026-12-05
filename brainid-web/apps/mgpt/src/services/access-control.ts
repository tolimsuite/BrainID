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

export type AccessSubjectType = 'GROUP' | 'ORG' | 'USER';

export type AccessSubjectQuery = AccessQuery & {
  subjectType?: AccessSubjectType;
  subjectId?: string;
  includeDescendants?: boolean;
};

export type AccessSubjectRequest = AccessRequest & {
  subjectType?: AccessSubjectType;
  subjectId?: string;
  includeDescendants?: boolean;
};

export async function fetchAppsInAccess(query: AccessSubjectQuery): Promise<PageResultAccessView> {
  return unwrapLegacyPage(
    (await accessControlApi.getAccessAccessAppsInGroupEndpoint({ query, currentUser: {} })).data
  );
}

export async function fetchAppsNotInAccess(
  query: AccessSubjectQuery
): Promise<PageResultAccessView> {
  return unwrapLegacyPage(
    (await accessControlApi.getAccessAccessAppsNotInGroupEndpoint({ query, currentUser: {} })).data
  );
}

export async function addAccess(request: AccessSubjectRequest): Promise<void> {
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
