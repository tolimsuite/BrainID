import { createFileRoute } from "@tanstack/react-router";

import { VerificationSecurityPage } from "../../../modules/verification/security";

export const Route = createFileRoute("/(mgt)/verification/security")({
  component: VerificationSecurityPage
});