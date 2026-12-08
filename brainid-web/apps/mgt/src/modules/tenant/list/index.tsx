import type { TenantSummary } from "@brainid/api-client";
import { PlusSignIcon, RefreshCwIcon, Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, toast } from "@brainid/share-ui";
import { useNavigate } from "@tanstack/react-router";
import { useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { Modal } from "../../../components/modal";
import { Pagination } from "../../../components/pagination";
import { Panel } from "../../../components/charts/panel";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { tenantsApi } from "../../../lib/tenants";
import { CreateTenantDialog } from "./components/create-tenant-dialog";
import { TenantTable } from "./components/tenant-table";
import { useTenants } from "./hooks/use-tenants";
import { TENANT_STATUS_FILTERS } from "./model";
import type { TenantStatusFilter } from "./model";

export function TenantListPage() {
  useLocale();
  const navigate = useNavigate();
  const [keyword, setKeyword] = useState("");
  const [status, setStatus] = useState<TenantStatusFilter>("all");
  const [applied, setApplied] = useState<{ keyword: string; status: TenantStatusFilter }>({
    keyword: "",
    status: "all"
  });
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [createOpen, setCreateOpen] = useState(false);
  const [pending, setPending] = useState<TenantSummary | null>(null);
  const [busy, setBusy] = useState(false);
  const { data, error, loading, reload } = useTenants(
    applied.keyword,
    applied.status,
    page,
    size
  );

  const items = data?.items ?? [];
  const total = Number(data?.total ?? 0);

  function query() {
    setApplied({ keyword, status });
    setPage(1);
  }

  function reset() {
    setKeyword("");
    setStatus("all");
    setApplied({ keyword: "", status: "all" });
    setPage(1);
  }

  async function toggleStatus() {
    if (!pending) {
      return;
    }
    const next = pending.status === "active" ? "disabled" : "active";
    setBusy(true);
    try {
      await tenantsApi.updateTenant({
        id: pending.id,
        tenantUpdateRequest: { name: pending.name, status: next }
      });
      toast.success(i18n.t("console.tenants.messages.statusUpdated"));
      setPending(null);
      reload();
    } catch {
      toast.error(i18n.t("console.tenants.messages.statusFailed"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <MgtPage
      actions={
        <Button size="sm" type="button" onClick={() => setCreateOpen(true)}>
          <HugeiconsIcon icon={PlusSignIcon} size={15} strokeWidth={1.8} />
          {i18n.t("console.tenants.create")}
        </Button>
      }
      title={i18n.t("console.tenants.title")}
    >
      <div className="flex flex-col gap-4">
        <Panel title={i18n.t("console.tenants.search.title")}>
          <div className="flex flex-wrap items-end gap-3">
            <label className="flex min-w-56 flex-1 flex-col gap-1.5">
              <span className="text-xs font-medium text-muted-foreground">
                {i18n.t("console.tenants.search.keyword")}
              </span>
              <Input
                name="keyword"
                placeholder={i18n.t("console.tenants.search.keywordPlaceholder")}
                value={keyword}
                onChange={(event) => setKeyword(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter") {
                    query();
                  }
                }}
              />
            </label>
            <label className="flex w-40 flex-col gap-1.5">
              <span className="text-xs font-medium text-muted-foreground">
                {i18n.t("console.tenants.search.status")}
              </span>
              <select
                className="h-9 rounded-md border border-input bg-transparent px-2.5 text-sm shadow-xs outline-none focus-visible:ring-3 focus-visible:ring-ring/50 dark:bg-input/30"
                name="status"
                value={status}
                onChange={(event) => setStatus(event.target.value as TenantStatusFilter)}
              >
                {TENANT_STATUS_FILTERS.map((option) => (
                  <option key={option} value={option}>
                    {i18n.t(`console.tenants.search.status_${option}`)}
                  </option>
                ))}
              </select>
            </label>
            <Button size="sm" type="button" onClick={query}>
              <HugeiconsIcon icon={Search01Icon} size={15} strokeWidth={1.8} />
              {i18n.t("console.tenants.search.submit")}
            </Button>
            <Button size="sm" type="button" variant="outline" onClick={reset}>
              <HugeiconsIcon icon={RefreshCwIcon} size={15} strokeWidth={1.8} />
              {i18n.t("console.tenants.search.reset")}
            </Button>
          </div>
        </Panel>

        {error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-16 text-center">
            <p className="text-sm text-muted-foreground">{i18n.t("console.tenants.error")}</p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.tenants.retry")}
            </Button>
          </div>
        ) : (
          <section className="flex flex-col rounded-xl border border-border bg-card text-card-foreground shadow-sm">
            <div className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}>
              <TenantTable
                items={items}
                onConfigure={(tenant) =>
                  void navigate({
                    to: "/tenants/config",
                    search: { tenantId: tenant.id }
                  })
                }
                onToggle={setPending}
              />
            </div>
            <Pagination
              loading={loading}
              page={page}
              size={size}
              total={total}
              onPage={setPage}
              onSize={(nextSize) => {
                setSize(nextSize);
                setPage(1);
              }}
            />
          </section>
        )}
      </div>

      {createOpen ? (
        <CreateTenantDialog onClose={() => setCreateOpen(false)} onCreated={reload} />
      ) : null}

      {pending ? (
        <Modal
          title={
            pending.status === "active"
              ? i18n.t("console.tenants.confirm.disableTitle")
              : i18n.t("console.tenants.confirm.enableTitle")
          }
          onClose={() => setPending(null)}
        >
          <p className="text-sm text-muted-foreground">
            {pending.status === "active"
              ? i18n.t("console.tenants.confirm.disableMessage", { name: pending.name })
              : i18n.t("console.tenants.confirm.enableMessage", { name: pending.name })}
          </p>
          <div className="mt-5 flex items-center justify-end gap-2">
            <Button
              disabled={busy}
              size="sm"
              type="button"
              variant="outline"
              onClick={() => setPending(null)}
            >
              {i18n.t("console.tenants.confirm.cancel")}
            </Button>
            <Button
              disabled={busy}
              size="sm"
              type="button"
              variant={pending.status === "active" ? "destructive" : "default"}
              onClick={() => void toggleStatus()}
            >
              {i18n.t("console.tenants.confirm.confirm")}
            </Button>
          </div>
        </Modal>
      ) : null}
    </MgtPage>
  );
}