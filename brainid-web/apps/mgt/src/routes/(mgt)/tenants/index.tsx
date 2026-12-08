import { createFileRoute } from "@tanstack/react-router";

import { TenantListPage } from "../../../modules/tenant/list";

export const Route = createFileRoute("/(mgt)/tenants/")({
  component: TenantListPage
});