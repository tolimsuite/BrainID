import { Button } from "@brainid/share-ui";
import { useNavigate } from "@tanstack/react-router";
import { useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { TabGroup } from "../../../components/tab-group";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { BasicPanel } from "./components/basic-panel";
import { BrandingPanel } from "./components/branding-panel";
import { MembersPanel } from "./components/members-panel";
import { useTenantConfig } from "./hooks/use-tenant-config";
import { useTenantOptions } from "./hooks/use-tenant-options";

const TABS = ["basic", "branding", "members"] as const;
type Tab = (typeof TABS)[number];

export function TenantConfigPage({ tenantId }: Readonly<{ tenantId: string | null }>) {
  useLocale();
  const navigate = useNavigate();
  const { loaded, tenants } = useTenantOptions();
  const selected = tenants.find((tenant) => tenant.id === tenantId) ?? tenants[0] ?? null;
  const effectiveId = selected?.id ?? null;
  const { profile, members, loading, error, reload } = useTenantConfig(effectiveId);
  const [tab, setTab] = useState<Tab>("basic");

  const selector =
    tenants.length > 0 ? (
      <select
        aria-label={i18n.t("console.tenantConfig.tenantLabel")}
        className="h-9 max-w-72 rounded-md border border-input bg-transparent px-2.5 text-sm shadow-xs outline-none focus-visible:ring-3 focus-visible:ring-ring/50 dark:bg-input/30"
        value={effectiveId ?? ""}
        onChange={(event) =>
          void navigate({
            to: "/tenants/config",
            search: { tenantId: event.target.value }
          })
        }
      >
        {tenants.map((tenant) => (
          <option key={tenant.id} value={tenant.id}>
            {tenant.code} · {tenant.name}
          </option>
        ))}
      </select>
    ) : undefined;

  return (
    <MgtPage actions={selector} title={i18n.t("console.tenantConfig.title")}>
      {!loaded ? (
        <div className="h-40 animate-pulse rounded-xl bg-muted" />
      ) : tenants.length === 0 ? (
        <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-16 text-center">
          <p className="text-sm text-muted-foreground">
            {i18n.t("console.tenantConfig.emptyDescription")}
          </p>
          <Button
            size="sm"
            type="button"
            variant="outline"
            onClick={() => void navigate({ to: "/tenants" })}
          >
            {i18n.t("console.tenantConfig.goToList")}
          </Button>
        </div>
      ) : error ? (
        <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-16 text-center">
          <p className="text-sm text-muted-foreground">{i18n.t("console.tenantConfig.error")}</p>
          <Button size="sm" type="button" variant="outline" onClick={reload}>
            {i18n.t("console.tenantConfig.retry")}
          </Button>
        </div>
      ) : profile === null ? (
        <div className="h-64 animate-pulse rounded-xl bg-muted" />
      ) : (
        <div className="flex flex-col gap-4">
          <TabGroup
            ariaLabel={i18n.t("console.tenantConfig.title")}
            options={TABS.map((key) => ({
              key,
              label: i18n.t(`console.tenantConfig.tabs.${key}`)
            }))}
            value={tab}
            onChange={setTab}
          />
          {tab === "basic" ? <BasicPanel profile={profile} onSaved={reload} /> : null}
          {tab === "branding" ? <BrandingPanel profile={profile} onSaved={reload} /> : null}
          {tab === "members" ? (
            <MembersPanel members={members} tenantId={profile.id} onChanged={reload} />
          ) : null}
          {loading ? (
            <p className="text-xs text-muted-foreground">
              {i18n.t("console.tenantConfig.loading")}
            </p>
          ) : null}
        </div>
      )}
    </MgtPage>
  );
}