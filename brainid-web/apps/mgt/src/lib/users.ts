import { UsersApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const usersApi = new UsersApi(undefined, "", authClient.http);