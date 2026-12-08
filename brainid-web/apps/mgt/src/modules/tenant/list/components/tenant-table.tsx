import type { TenantSummary } from "@brainid/api-client";

import { i18n } from "../../../../i18n";
import { formatDate, memberCount, orgUnitCount, statusClass, statusLabel } from "../model";

interface TenantTableProps {
  items: TenantSummary[];
  onConfigure: (tenant: TenantSummary) => void;
  onToggle: (tenant: TenantSummary) => void;
}

export function TenantTable({ items, onConfigure, onToggle }: Readonly<TenantTableProps>) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[900px] border-collapse text-sm">
        <caption className="sr-only">{i18n.t("console.tenants.table.caption")}</caption>
        <thead className="bg-muted/50 text-left text-xs text-muted-foreground">
          <tr>
            <th className="px-4 py-3 font-medium">{i18n.t("console.tenants.table.code")}</th>
            <th className="px-4 py-3 font-medium">{i18n.t("console.tenants.table.name")}</th>
            <th className="px-4 py-3 font-medium">{i18n.t("console.tenants.table.status")}</th>
            <th className="px-4 py-3 text-right font-medium">
              {i18n.t("console.tenants.table.members")}
            </th>
            <th className="px-4 py-3 text-right font-medium">
              {i18n.t("console.tenants.table.orgUnits")}
            </th>
            <th className="px-4 py-3 font-medium">{i18n.t("console.tenants.table.createdAt")}</th>
            <th className="px-4 py-3 font-medium">{i18n.t("console.tenants.table.actions")}</th>
          </tr>
        </thead>
        <tbody>
          {items.length === 0 ? (
            <tr>
              <td className="px-4 py-12 text-center text-sm text-muted-foreground" colSpan={7}>
                {i18n.t("console.tenants.table.empty")}
              </td>
            </tr>
          ) : (
            items.map((tenant) => (
              <tr className="border-b border-border/60 last:border-0" key={tenant.id}>
                <td className="px-4 py-3 font-mono text-xs whitespace-nowrap">{tenant.code}</td>
                <td className="px-4 py-3 font-medium">{tenant.name}</td>
                <td className="px-4 py-3">
                  <span
                    className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium ${statusClass(tenant.status)}`}
                  >
                    {statusLabel(tenant.status)}
                  </span>
                </td>
                <td className="px-4 py-3 text-right tabular-nums">
                  {i18n.formatNumber(memberCount(tenant))}
                </td>
                <td className="px-4 py-3 text-right tabular-nums">
                  {i18n.formatNumber(orgUnitCount(tenant))}
                </td>
                <td className="px-4 py-3 text-xs whitespace-nowrap text-muted-foreground">
                  {formatDate(tenant.createdAt)}
                </td>
                <td className="px-4 py-3 text-xs whitespace-nowrap">
                  <div className="flex items-center gap-3">
                    <button
                      className="font-medium text-chart-2 outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50"
                      type="button"
                      onClick={() => onConfigure(tenant)}
                    >
                      {i18n.t("console.tenants.table.configure")}
                    </button>
                    <button
                      className={
                        tenant.status === "active"
                          ? "font-medium text-destructive outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50"
                          : "font-medium text-success outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50"
                      }
                      type="button"
                      onClick={() => onToggle(tenant)}
                    >
                      {tenant.status === "active"
                        ? i18n.t("console.tenants.table.disable")
                        : i18n.t("console.tenants.table.enable")}
                    </button>
                  </div>
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );
}