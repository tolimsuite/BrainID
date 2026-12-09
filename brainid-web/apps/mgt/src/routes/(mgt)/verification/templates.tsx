import { createFileRoute } from "@tanstack/react-router";

import { VerificationTemplatesPage } from "../../../modules/verification/templates";

export const Route = createFileRoute("/(mgt)/verification/templates")({
  component: VerificationTemplatesPage
});