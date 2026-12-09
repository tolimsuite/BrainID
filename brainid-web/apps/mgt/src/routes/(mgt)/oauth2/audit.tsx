import { createFileRoute } from "@tanstack/react-router";

import { AuditLogsPage } from "../../../modules/logs/audit";

export const Route = createFileRoute("/(mgt)/oauth2/audit")({
  component: () => <AuditLogsPage category="protocol" />
});