import { createFileRoute } from "@tanstack/react-router";

import { RequestLogsPage } from "../../../modules/logs/request";

export const Route = createFileRoute("/(mgt)/logs/exception")({
  component: () => <RequestLogsPage mode="exception" />
});