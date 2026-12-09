import { createFileRoute } from "@tanstack/react-router";

import { SystemGlobalParametersPage } from "../../../../modules/system/global";

export const Route = createFileRoute("/(mgt)/system/parameters/global")({
  component: SystemGlobalParametersPage
});