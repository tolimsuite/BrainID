import { createFileRoute } from "@tanstack/react-router";

import { SystemPasswordParametersPage } from "../../../../modules/system/password";

export const Route = createFileRoute("/(mgt)/system/parameters/password")({
  component: SystemPasswordParametersPage
});