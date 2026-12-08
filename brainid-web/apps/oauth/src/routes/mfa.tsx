import { createFileRoute } from "@tanstack/react-router";

import { MfaPage } from "../modules/mfa/mfa-page";

export const Route = createFileRoute("/mfa")({
  component: MfaPage
});