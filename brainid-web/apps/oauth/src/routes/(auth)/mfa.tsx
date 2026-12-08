import { createFileRoute } from "@tanstack/react-router";

import { MfaPage } from "../../modules/mfa";

export const Route = createFileRoute("/(auth)/mfa")({
  component: MfaPage
});