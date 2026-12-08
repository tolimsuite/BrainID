import { createFileRoute } from "@tanstack/react-router";

import { TenantDataSourcePage } from "../../../modules/tenant/data-source";

export const Route = createFileRoute("/(mgt)/tenants/data-sources")({
  component: TenantDataSourcePage
});