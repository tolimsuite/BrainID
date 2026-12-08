import { Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input } from "@brainid/share-ui";
import type { ReactNode } from "react";

import { Panel } from "../../../../components/charts/panel";
import { TabGroup } from "../../../../components/tab-group";
import { i18n } from "../../../../i18n";
import { LOG_SORTS } from "../model";
import type { LogForm, LogSort } from "../model";

interface SearchPanelProps {
  form: LogForm;
  onChange: (form: LogForm) => void;
  onSortChange: (sort: LogSort) => void;
  onSubmit: () => void;
  sort: LogSort;
}

function Field({
  children,
  className,
  label
}: Readonly<{ children: ReactNode; className?: string; label: string }>) {
  return (
    <label className={`flex flex-col gap-1.5 ${className ?? ""}`}>
      <span className="text-xs font-medium text-muted-foreground">{label}</span>
      {children}
    </label>
  );
}

export function SearchPanel({
  form,
  onChange,
  onSortChange,
  onSubmit,
  sort
}: Readonly<SearchPanelProps>) {
  function update<K extends keyof LogForm>(key: K, value: LogForm[K]) {
    onChange({ ...form, [key]: value });
  }

  return (
    <Panel title={i18n.t("console.apiRequestMonitor.search.title")}>
      <form
        onSubmit={(event) => {
          event.preventDefault();
          onSubmit();
        }}
      >
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
          <Field label={i18n.t("console.apiRequestMonitor.search.requestId")}>
            <Input
              name="requestId"
              placeholder={i18n.t("console.apiRequestMonitor.search.requestIdPlaceholder")}
              value={form.requestId}
              onChange={(event) => update("requestId", event.target.value)}
            />
          </Field>
          <Field label={i18n.t("console.apiRequestMonitor.search.ip")}>
            <Input
              name="ip"
              placeholder={i18n.t("console.apiRequestMonitor.search.ipPlaceholder")}
              value={form.ip}
              onChange={(event) => update("ip", event.target.value)}
            />
          </Field>
          <Field label={i18n.t("console.apiRequestMonitor.search.path")}>
            <Input
              name="path"
              placeholder={i18n.t("console.apiRequestMonitor.search.pathPlaceholder")}
              value={form.path}
              onChange={(event) => update("path", event.target.value)}
            />
          </Field>
          <Field label={i18n.t("console.apiRequestMonitor.search.token")}>
            <Input
              autoComplete="off"
              name="token"
              placeholder={i18n.t("console.apiRequestMonitor.search.tokenPlaceholder")}
              value={form.token}
              onChange={(event) => update("token", event.target.value)}
            />
          </Field>
          <Field label={i18n.t("console.apiRequestMonitor.search.userId")}>
            <Input
              name="userId"
              placeholder={i18n.t("console.apiRequestMonitor.search.userIdPlaceholder")}
              value={form.userId}
              onChange={(event) => update("userId", event.target.value)}
            />
          </Field>
          <Field label={i18n.t("console.apiRequestMonitor.search.adminId")}>
            <Input
              name="adminId"
              placeholder={i18n.t("console.apiRequestMonitor.search.adminIdPlaceholder")}
              value={form.adminId}
              onChange={(event) => update("adminId", event.target.value)}
            />
          </Field>
          <div className="flex flex-col gap-1.5 md:col-span-2">
            <span className="text-xs font-medium text-muted-foreground">
              {i18n.t("console.apiRequestMonitor.search.time")}
            </span>
            <div className="flex items-center gap-2">
              <Input
                aria-label={i18n.t("console.apiRequestMonitor.search.from")}
                name="from"
                type="date"
                value={form.from}
                onChange={(event) => update("from", event.target.value)}
              />
              <span className="text-xs text-muted-foreground">
                {i18n.t("console.apiRequestMonitor.search.to")}
              </span>
              <Input
                aria-label={i18n.t("console.apiRequestMonitor.search.toDate")}
                name="to"
                type="date"
                value={form.to}
                onChange={(event) => update("to", event.target.value)}
              />
            </div>
          </div>
          <Field label={i18n.t("console.apiRequestMonitor.search.status")}>
            <Input
              inputMode="numeric"
              name="status"
              placeholder={i18n.t("console.apiRequestMonitor.search.statusPlaceholder")}
              value={form.status}
              onChange={(event) => update("status", event.target.value)}
            />
          </Field>
          <div className="flex flex-col gap-1.5 xl:col-span-3">
            <span className="text-xs font-medium text-muted-foreground">
              {i18n.t("console.apiRequestMonitor.search.sort")}
            </span>
            <TabGroup
              ariaLabel={i18n.t("console.apiRequestMonitor.search.sort")}
              onChange={onSortChange}
              options={LOG_SORTS.map((key) => ({
                key,
                label: i18n.t(`console.apiRequestMonitor.search.sort_${key}`)
              }))}
              value={sort}
            />
          </div>
        </div>
        <div className="mt-4">
          <Button type="submit">
            <HugeiconsIcon icon={Search01Icon} size={16} strokeWidth={1.8} />
            {i18n.t("console.apiRequestMonitor.search.submit")}
          </Button>
        </div>
      </form>
    </Panel>
  );
}