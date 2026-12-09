import { createFileRoute } from "@tanstack/react-router";

import { VerificationRecordsPage } from "../../../modules/verification/records";

export const Route = createFileRoute("/(mgt)/verification/records")({
  component: VerificationRecordsPage
});