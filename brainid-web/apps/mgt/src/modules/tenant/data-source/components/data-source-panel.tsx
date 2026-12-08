import type { TenantDataSourceView } from "@brainid/api-client";
import { Button, Input, Select, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { Panel } from "../../../../components/charts/panel";
import { Modal } from "../../../../components/modal";
import { i18n } from "../../../../i18n";
import { tenantsApi } from "../../../../lib/tenants";
import { formFromView, requestFromForm, SSL_MODES, validForm } from "../model";
import type { DataSourceForm } from "../model";

interface DataSourcePanelProps {
  onChanged: () => void;
  tenantId: string;
  view: TenantDataSourceView;
}

function formatTime(value: string | null | undefined): string {
  if (!value) {
    return "—";
  }
  return i18n.formatDate(value, {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit"
  });
}

export function DataSourcePanel({ onChanged, tenantId, view }: Readonly<DataSourcePanelProps>) {
  const [form, setForm] = useState<DataSourceForm>(formFromView(view));
  const [busy, setBusy] = useState<string | null>(null);
  const [confirmMigrate, setConfirmMigrate] = useState(false);

  useEffect(() => {
    setForm(formFromView(view));
  }, [view]);

  function update<K extends keyof DataSourceForm>(key: K, value: DataSourceForm[K]) {
    setForm((previous) => ({ ...previous, [key]: value }));
  }

  async function save() {
    if (!validForm(form)) {
      toast.error(i18n.t("console.tenantDataSource.validation"));
      return;
    }
    setBusy("save");
    try {
      await tenantsApi.upsertTenantDataSource({
        id: tenantId,
        tenantDataSourceUpsertRequest: requestFromForm(form)
      });
      toast.success(i18n.t("console.tenantDataSource.saved"));
      onChanged();
    } catch {
      toast.error(i18n.t("console.tenantDataSource.saveFailed"));
    } finally {
      setBusy(null);
    }
  }

  async function test() {
    setBusy("test");
    try {
      const response = await tenantsApi.testTenantDataSource({ id: tenantId });
      if (response.data.ok) {
        toast.success(i18n.t("console.tenantDataSource.testOk"));
      } else {
        toast.error(response.data.message);
      }
      onChanged();
    } catch {
      toast.error(i18n.t("console.tenantDataSource.testFailed"));
    } finally {
      setBusy(null);
    }
  }

  async function migrate() {
    setBusy("migrate");
    setConfirmMigrate(false);
    try {
      const response = await tenantsApi.migrateTenantDataSource({ id: tenantId });
      if (response.data.status === "ready") {
        toast.success(i18n.t("console.tenantDataSource.migrated"));
      } else {
        toast.error(
          response.data.lastError ?? i18n.t("console.tenantDataSource.migrateFailed")
        );
      }
      onChanged();
    } catch {
      toast.error(i18n.t("console.tenantDataSource.migrateFailed"));
    } finally {
      setBusy(null);
    }
  }

  async function toggle() {
    setBusy("toggle");
    try {
      await tenantsApi.setTenantDataSourceEnabled({
        id: tenantId,
        tenantDataSourceEnabledRequest: { enabled: !view.enabled }
      });
      toast.success(
        view.enabled
          ? i18n.t("console.tenantDataSource.disabled")
          : i18n.t("console.tenantDataSource.enabled")
      );
      onChanged();
    } catch {
      toast.error(i18n.t("console.tenantDataSource.enableFailed"));
    } finally {
      setBusy(null);
    }
  }

  async function routingCheck() {
    setBusy("routing");
    try {
      const response = await tenantsApi.checkTenantDataSourceRouting({ id: tenantId });
      if (!response.data.enabled) {
        toast.error(i18n.t("console.tenantDataSource.routingDisabled"));
      } else if (response.data.matched) {
        toast.success(
          i18n.t("console.tenantDataSource.routingMatched", {
            database: response.data.routedDatabase ?? ""
          })
        );
      } else {
        toast.error(i18n.t("console.tenantDataSource.routingMismatch"));
      }
    } catch {
      toast.error(i18n.t("console.tenantDataSource.testFailed"));
    } finally {
      setBusy(null);
    }
  }

  const ready = view.status === "ready";
  const statusLabel = !view.configured
    ? i18n.t("console.tenantDataSource.status.unconfigured")
    : ready
      ? i18n.t("console.tenantDataSource.status.ready")
      : i18n.t("console.tenantDataSource.status.draft");

  return (
    <Panel
      description={i18n.t("console.tenantDataSource.formDescription")}
      title={i18n.t("console.tenantDataSource.formTitle")}
    >
      <div className="mb-4 flex flex-wrap items-center gap-x-5 gap-y-1 rounded-lg bg-muted/50 px-3 py-2 text-xs text-muted-foreground">
        <span>
          {i18n.t("console.tenantDataSource.statusLabel")}:{" "}
          <span className={ready ? "font-medium text-success" : "font-medium text-foreground"}>
            {statusLabel}
          </span>
        </span>
        <span>
          {i18n.t("console.tenantDataSource.schemaVersion")}:{" "}
          <span className="font-medium text-foreground">{view.schemaVersion ?? "—"}</span>
        </span>
        <span>
          {i18n.t("console.tenantDataSource.lastChecked")}:{" "}
          {formatTime(view.lastCheckedAt)}
        </span>
        <span>
          {i18n.t("console.tenantDataSource.routing")}:{" "}
          {view.enabled
            ? i18n.t("console.tenantDataSource.status.enabled")
            : i18n.t("console.tenantDataSource.status.disabled")}
        </span>
        {view.lastError ? (
          <span className="text-destructive">
            {i18n.t("console.tenantDataSource.lastError", { error: view.lastError })}
          </span>
        ) : null}
      </div>

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.host")}
          </span>
          <Input name="host" value={form.host} onChange={(event) => update("host", event.target.value)} />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.port")}
          </span>
          <Input inputMode="numeric" name="port" value={form.port} onChange={(event) => update("port", event.target.value)} />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.database")}
          </span>
          <Input name="databaseName" value={form.databaseName} onChange={(event) => update("databaseName", event.target.value)} />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.schema")}
          </span>
          <Input name="schemaName" value={form.schemaName} onChange={(event) => update("schemaName", event.target.value)} />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.username")}
          </span>
          <Input name="username" value={form.username} onChange={(event) => update("username", event.target.value)} />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.password")}
          </span>
          <Input
            autoComplete="new-password"
            name="password"
            placeholder={
              view.hasPassword
                ? i18n.t("console.tenantDataSource.fields.passwordSaved")
                : undefined
            }
            type="password"
            value={form.password}
            onChange={(event) => update("password", event.target.value)}
          />
        </label>
        <div className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.sslMode")}
          </span>
          <Select
            ariaLabel={i18n.t("console.tenantDataSource.fields.sslMode")}
            value={form.sslMode}
            onValueChange={(value) => update("sslMode", value)}
            options={SSL_MODES.map((mode) => ({ value: mode, label: mode }))}
          />
        </div>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.poolMax")}
          </span>
          <Input inputMode="numeric" name="poolMax" value={form.poolMax} onChange={(event) => update("poolMax", event.target.value)} />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.poolMin")}
          </span>
          <Input inputMode="numeric" name="poolMin" value={form.poolMin} onChange={(event) => update("poolMin", event.target.value)} />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantDataSource.fields.timeout")}
          </span>
          <Input
            inputMode="numeric"
            name="connectTimeoutMs"
            value={form.connectTimeoutMs}
            onChange={(event) => update("connectTimeoutMs", event.target.value)}
          />
        </label>
      </div>

      <div className="mt-4 flex flex-wrap items-center gap-2">
        <Button disabled={busy !== null} size="sm" type="button" onClick={() => void save()}>
          {i18n.t("console.tenantDataSource.save")}
        </Button>
        <Button
          disabled={busy !== null || !view.configured}
          size="sm"
          type="button"
          variant="outline"
          onClick={() => void test()}
        >
          {busy === "test"
            ? i18n.t("console.tenantDataSource.testing")
            : i18n.t("console.tenantDataSource.test")}
        </Button>
        <Button
          disabled={busy !== null || !view.configured}
          size="sm"
          type="button"
          variant="outline"
          onClick={() => setConfirmMigrate(true)}
        >
          {busy === "migrate"
            ? i18n.t("console.tenantDataSource.migrating")
            : i18n.t("console.tenantDataSource.migrate")}
        </Button>
        <Button
          disabled={busy !== null || !ready}
          size="sm"
          title={ready ? undefined : i18n.t("console.tenantDataSource.enableRequiresReady")}
          type="button"
          variant={view.enabled ? "destructive" : "default"}
          onClick={() => void toggle()}
        >
          {view.enabled
            ? i18n.t("console.tenantDataSource.disable")
            : i18n.t("console.tenantDataSource.enable")}
        </Button>
        <Button
          disabled={busy !== null || !view.configured}
          size="sm"
          type="button"
          variant="outline"
          onClick={() => void routingCheck()}
        >
          {i18n.t("console.tenantDataSource.routingCheck")}
        </Button>
      </div>

      {confirmMigrate ? (
        <Modal
          title={i18n.t("console.tenantDataSource.migrateTitle")}
          onClose={() => setConfirmMigrate(false)}
        >
          <p className="text-sm text-muted-foreground">
            {i18n.t("console.tenantDataSource.migrateMessage")}
          </p>
          <div className="mt-5 flex items-center justify-end gap-2">
            <Button
              disabled={busy !== null}
              size="sm"
              type="button"
              variant="outline"
              onClick={() => setConfirmMigrate(false)}
            >
              {i18n.t("console.tenantDataSource.migrateCancel")}
            </Button>
            <Button
              disabled={busy !== null}
              size="sm"
              type="button"
              onClick={() => void migrate()}
            >
              {i18n.t("console.tenantDataSource.migrateConfirm")}
            </Button>
          </div>
        </Modal>
      ) : null}
    </Panel>
  );
}