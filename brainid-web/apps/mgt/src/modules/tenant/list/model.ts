import type { TenantSummary } from "@brainid/api-client";

import { i18n } from "../../../i18n";

export type TenantStatusFilter = "all" | "active" | "disabled";

export const TENANT_STATUS_FILTERS: readonly TenantStatusFilter[] = ["all", "active", "disabled"];

export function statusLabel(status: string): string {
  return i18n.t(`console.tenants.status.${status}`);
}

export function statusClass(status: string): string {
  return status === "active"
    ? "bg-success/10 text-success"
    : "bg-muted text-muted-foreground";
}

export function formatDate(value: string): string {
  return i18n.formatDate(value, { year: "numeric", month: "2-digit", day: "2-digit" });
}

export function memberCount(tenant: TenantSummary): number {
  return Number(tenant.members);
}

export function orgUnitCount(tenant: TenantSummary): number {
  return Number(tenant.orgUnits);
}