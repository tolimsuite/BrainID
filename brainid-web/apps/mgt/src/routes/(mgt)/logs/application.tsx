import { createFileRoute } from "@tanstack/react-router";

import { AuditLogsPage } from "../../../modules/logs/audit";

export const Route = createFileRoute("/(mgt)/logs/application")({
  component: () => <AuditLogsPage category="application" />
});