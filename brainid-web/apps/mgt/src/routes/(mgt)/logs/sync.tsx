import { createFileRoute } from "@tanstack/react-router";

import { SyncLogsPage } from "../../../modules/logs/sync";

export const Route = createFileRoute("/(mgt)/logs/sync")({
  component: SyncLogsPage
});