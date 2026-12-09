import { createFileRoute } from "@tanstack/react-router";

import { AuditLogsPage } from "../../../modules/logs/audit";

export const Route = createFileRoute("/(mgt)/logs/system")({
  component: () => <AuditLogsPage category="system" />
});