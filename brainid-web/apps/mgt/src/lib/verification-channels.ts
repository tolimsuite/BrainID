import { VerificationChannelsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const verificationChannelsApi = new VerificationChannelsApi(
  undefined,
  "",
  authClient.http
);