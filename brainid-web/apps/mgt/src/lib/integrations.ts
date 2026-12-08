import { IntegrationsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const integrationsApi = new IntegrationsApi(undefined, "", authClient.http);