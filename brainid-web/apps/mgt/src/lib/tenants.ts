import { TenantsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const tenantsApi = new TenantsApi(undefined, "", authClient.http);