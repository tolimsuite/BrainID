import { VerificationRecordsApi } from "@brainid/api-client";

import { authClient } from "./auth";

export const verificationRecordsApi = new VerificationRecordsApi(
  undefined,
  "",
  authClient.http
);