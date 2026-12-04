import {
  AppsApi,
  type ApplicationDto,
  type ApplicationQuery,
  type PageResultApplicationDto
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const appsApi = new AppsApi(undefined, '', authClient.http);

export async function fetchApplications(
  query: ApplicationQuery
): Promise<PageResultApplicationDto> {
  return unwrap((await appsApi.getAppsFetch({ query, currentUser: {} })).data);
}

export async function initializeApplication(): Promise<ApplicationDto> {
  return unwrap((await appsApi.getAppsInit()).data);
}

export async function createApplication(application: ApplicationDto): Promise<void> {
  unwrap((await appsApi.postAppsAdd({ currentUser: {}, applicationDto: application })).data);
}

export async function updateApplication(application: ApplicationDto): Promise<void> {
  unwrap((await appsApi.putAppsUpdate({ currentUser: {}, applicationDto: application })).data);
}

export async function deleteApplications(ids: string[]): Promise<void> {
  unwrap((await appsApi.deleteAppsDelete({ ids, currentUser: {} })).data);
}
