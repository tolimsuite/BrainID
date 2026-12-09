import { createFileRoute } from "@tanstack/react-router";

import { AuditLogsPage } from "../../../modules/logs/audit";

export const Route = createFileRoute("/(mgt)/logs/security")({
  component: () => <AuditLogsPage category="security" />
});