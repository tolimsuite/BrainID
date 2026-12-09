import { AppsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const appsApi = new AppsApi(undefined, "", authClient.http);
