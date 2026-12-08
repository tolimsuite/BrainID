import { createFileRoute } from "@tanstack/react-router";

import { SecurityDashboardPage } from "../../../modules/databoard/security";

export const Route = createFileRoute("/(mgt)/dashboards/security")({
  component: SecurityDashboardPage
});