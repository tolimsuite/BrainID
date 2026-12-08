import { createFileRoute } from "@tanstack/react-router";

import { ApiRequestMonitorPage } from "../../../modules/monitor/api-request-monitor";

export const Route = createFileRoute("/(mgt)/monitor/api-request-monitor")({
  component: ApiRequestMonitorPage
});
