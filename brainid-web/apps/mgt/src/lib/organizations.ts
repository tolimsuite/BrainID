import { OrganizationsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const organizationsApi = new OrganizationsApi(undefined, "", authClient.http);