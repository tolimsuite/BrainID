import { Button, Select } from "@brainid/share-ui";
import { useNavigate } from "@tanstack/react-router";
import { useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { useTenantOptions } from "../../../hooks/use-tenant-options";
import { i18n } from "../../../i18n";
import { DataSourcePanel } from "./components/data-source-panel";
import { useTenantDataSource } from "./hooks/use-tenant-data-source";

export function TenantDataSourcePage() {
  useLocale();
  const navigate = useNavigate();
  const { loaded, tenants } = useTenantOptions();
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const selected = tenants.find((tenant) => tenant.id === selectedId) ?? tenants[0] ?? null;
  const { data, loading, error, reload } = useTenantDataSource(selected?.id ?? null);

  const selector =
    tenants.length > 0 ? (
      <Select
        ariaLabel={i18n.t("console.tenantDataSource.tenantLabel")}
        className="w-72"
        value={selected?.id ?? ""}
        onValueChange={setSelectedId}
        options={tenants.map((tenant) => ({
          value: tenant.id,
          label: `${tenant.code} · ${tenant.name}`
        }))}
      />
    ) : undefined;

  return (
    <MgtPage actions={selector} title={i18n.t("console.tenantDataSource.title")}>
      {!loaded ? (
        <div className="h-40 animate-pulse rounded-xl bg-muted" />
      ) : tenants.length === 0 ? (
        <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-16 text-center">
          <p className="text-sm text-muted-foreground">
            {i18n.t("console.tenantDataSource.emptyDescription")}
          </p>
          <Button
            size="sm"
            type="button"
            variant="outline"
            onClick={() => void navigate({ to: "/tenants" })}
          >
            {i18n.t("console.tenantDataSource.goToList")}
          </Button>
        </div>
      ) : error ? (
        <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-16 text-center">
          <p className="text-sm text-muted-foreground">
            {i18n.t("console.tenantDataSource.error")}
          </p>
          <Button size="sm" type="button" variant="outline" onClick={reload}>
            {i18n.t("console.tenantDataSource.retry")}
          </Button>
        </div>
      ) : data === null || (loading && data === null) ? (
        <div className="h-64 animate-pulse rounded-xl bg-muted" />
      ) : (
        <DataSourcePanel tenantId={selected.id} view={data} onChanged={reload} />
      )}
    </MgtPage>
  );
}