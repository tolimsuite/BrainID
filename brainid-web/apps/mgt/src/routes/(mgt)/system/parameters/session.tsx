import { createFileRoute } from "@tanstack/react-router";

import { SystemSessionParametersPage } from "../../../../modules/system/session";

export const Route = createFileRoute("/(mgt)/system/parameters/session")({
  component: SystemSessionParametersPage
});