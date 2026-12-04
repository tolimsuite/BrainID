import {
  ResourcesApi,
  type PageResultResourceView,
  type ResourceQuery,
  type ResourceView
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const resourcesApi = new ResourcesApi(undefined, '', authClient.http);

export async function fetchResources(query: ResourceQuery): Promise<PageResultResourceView> {
  return unwrap((await resourcesApi.getPermissionsResourcesFetch({ query, currentUser: {} })).data);
}

export async function createResource(resource: ResourceView): Promise<void> {
  unwrap(
    (await resourcesApi.postPermissionsResourcesAdd({ currentUser: {}, resourceView: resource }))
      .data
  );
}

export async function updateResource(resource: ResourceView): Promise<void> {
  unwrap(
    (await resourcesApi.putPermissionsResourcesUpdate({ currentUser: {}, resourceView: resource }))
      .data
  );
}

export async function deleteResources(ids: string[]): Promise<void> {
  unwrap((await resourcesApi.deletePermissionsResourcesDelete({ ids, currentUser: {} })).data);
}
