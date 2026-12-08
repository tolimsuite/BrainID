import { createFileRoute } from "@tanstack/react-router";

import { TenantConfigPage } from "../../../modules/tenant/config";

export const Route = createFileRoute("/(mgt)/tenants/config")({
  validateSearch: (search: Record<string, unknown>) => ({
    tenantId: typeof search.tenantId === "string" ? search.tenantId : undefined
  }),
  component: TenantConfigRoute
});

function TenantConfigRoute() {
  const search = Route.useSearch();
  return <TenantConfigPage tenantId={search.tenantId ?? null} />;
}