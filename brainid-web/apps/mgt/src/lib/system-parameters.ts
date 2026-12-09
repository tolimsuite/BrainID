import { SystemParametersApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const systemParametersApi = new SystemParametersApi(undefined, "", authClient.http);