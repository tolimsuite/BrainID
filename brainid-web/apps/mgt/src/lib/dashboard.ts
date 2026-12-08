import { DashboardApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const dashboardApi = new DashboardApi(undefined, "", authClient.http);