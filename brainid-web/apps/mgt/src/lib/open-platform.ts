import { OpenPlatformApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const openPlatformApi = new OpenPlatformApi(undefined, "", authClient.http);