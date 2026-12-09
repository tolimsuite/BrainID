import { SyncEndpointsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const syncEndpointsApi = new SyncEndpointsApi(undefined, "", authClient.http);