import { GroupsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const groupsApi = new GroupsApi(undefined, "", authClient.http);