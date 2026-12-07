import {
  OrganizationsApi,
  type OrganizationQuery,
  type OrganizationView,
  type PageResultOrganizationView,
  type TreeAttributesView
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const organizationsApi = new OrganizationsApi(undefined, '', authClient.http);

export async function fetchOrganizations(
  query: OrganizationQuery
): Promise<PageResultOrganizationView> {
  return unwrap((await organizationsApi.getOrgsFetch({ query, currentUser: {} })).data);
}

export async function fetchOrganizationTree(): Promise<TreeAttributesView> {
  return unwrap((await organizationsApi.getOrgsTree({ currentUser: {} })).data);
}

export async function fetchOrganization(id: string): Promise<OrganizationView> {
  return unwrap((await organizationsApi.getOrgsGetById({ id, currentUser: {} })).data);
}

export async function createOrganization(organization: OrganizationView): Promise<void> {
  unwrap(
    (
      await organizationsApi.postOrgsAdd({
        currentUser: {},
        organizationView: organization
      })
    ).data
  );
}

export async function updateOrganization(organization: OrganizationView): Promise<void> {
  unwrap(
    (
      await organizationsApi.putOrgsUpdate({
        currentUser: {},
        organizationView: organization
      })
    ).data
  );
}

export async function deleteOrganizations(ids: string[]): Promise<void> {
  unwrap((await organizationsApi.deleteOrgsDelete({ ids, currentUser: {} })).data);
}
