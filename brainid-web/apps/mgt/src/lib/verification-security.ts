import { VerificationSecurityApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const verificationSecurityApi = new VerificationSecurityApi(undefined, "", authClient.http);