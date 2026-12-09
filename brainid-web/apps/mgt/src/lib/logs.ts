import { LogsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const logsApi = new LogsApi(undefined, "", authClient.http);