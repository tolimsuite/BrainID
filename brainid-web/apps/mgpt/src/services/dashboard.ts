import { DashboardApi, type Dashboard } from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const dashboardApi = new DashboardApi(undefined, '', authClient.http);

export async function fetchDashboard(): Promise<Dashboard> {
  return unwrap((await dashboardApi.getDashboard({ currentUser: {} })).data);
}
