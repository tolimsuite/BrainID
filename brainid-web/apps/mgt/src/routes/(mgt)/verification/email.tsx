import { createFileRoute } from "@tanstack/react-router";

import { EmailVerificationPage } from "../../../modules/verification/email";

export const Route = createFileRoute("/(mgt)/verification/email")({
  component: EmailVerificationPage
});