import { MonitorApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const monitorApi = new MonitorApi(undefined, "", authClient.http);