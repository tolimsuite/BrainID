import { createFileRoute } from "@tanstack/react-router";

import { HostBoardPage } from "../../../modules/monitor/host";

export const Route = createFileRoute("/(mgt)/monitor/hosts")({
  component: HostBoardPage
});