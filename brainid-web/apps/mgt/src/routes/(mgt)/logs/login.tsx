import { createFileRoute } from "@tanstack/react-router";

import { AuditLogsPage } from "../../../modules/logs/audit";

export const Route = createFileRoute("/(mgt)/logs/login")({
  component: () => <AuditLogsPage category="login" />
});