import { createFileRoute } from "@tanstack/react-router";

import { ApiRequestsBoardPage } from "../../../modules/monitor/api-requests";

export const Route = createFileRoute("/(mgt)/monitor/api-requests")({
  component: ApiRequestsBoardPage
});