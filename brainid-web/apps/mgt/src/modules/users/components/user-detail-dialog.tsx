import type { UserBindingView, UserLoginRecord } from "@brainid/api-client";
import {
  Badge,
  Button,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Separator
} from "@brainid/share-ui";
import type { ReactNode } from "react";

import { i18n } from "../../../i18n";
import { dingtalkLogo, feishuLogo } from "../../../lib/assets";
import { formatDateTime } from "../../../lib/format";
import { useUserDetail } from "../hooks/use-user-detail";

const PROVIDERS = [
  { key: "feishu", labelKey: "console.thirdParty.tabs.feishu", logo: feishuLogo },
  { key: "dingtalk", labelKey: "console.thirdParty.tabs.dingtalk", logo: dingtalkLogo }
] as const;

function Section({ children, title }: Readonly<{ children: ReactNode; title: string }>) {
  return (
    <section className="flex flex-col gap-3">
      <div className="flex items-center gap-3">
        <h3 className="shrink-0 text-sm font-semibold">{title}</h3>
        <Separator className="flex-1" />
      </div>
      {children}
    </section>
  );
}

function Info({ children, label }: Readonly<{ children: ReactNode; label: string }>) {
  return (
    <div className="flex flex-col gap-0.5">
      <span className="text-xs text-muted-foreground">{label}</span>
      <span className="text-sm break-words">{children}</span>
    </div>
  );
}

export function UserBindingsSection({ bindings }: Readonly<{ bindings: UserBindingView[] }>) {
  return (
    <div className="grid grid-cols-2 gap-3 md:grid-cols-3">
      {PROVIDERS.map((provider) => {
        const bound = bindings.find((binding) => binding.provider === provider.key);
        return (
          <div
            className="flex flex-col gap-1 rounded-lg border border-border bg-card p-3"
            key={provider.key}
          >
            <div className="flex items-center gap-2">
              <img alt="" className="size-5" src={provider.logo} />
              <span className="text-sm font-medium">{i18n.t(provider.labelKey)}</span>
            </div>
            <p className="truncate text-xs text-muted-foreground">
              {bound === undefined
                ? i18n.t("console.users.table.unbound")
                : `${i18n.t("console.users.detail.bound")} · ${bound.externalId}`}
            </p>
          </div>
        );
      })}
    </div>
  );
}

export function UserLoginsSection({ records }: Readonly<{ records: UserLoginRecord[] }>) {
  if (records.length === 0) {
    return (
      <p className="rounded-lg border border-dashed border-border px-4 py-8 text-center text-sm text-muted-foreground">
        {i18n.t("console.users.detail.noLogins")}
      </p>
    );
  }
  return (
    <div className="flex flex-col divide-y divide-border rounded-lg border border-border">
      {records.map((record, index) => (
        <div
          className="flex items-center justify-between gap-3 px-3 py-2 text-sm"
          key={`${record.occurredAt}-${index}`}
        >
          <span className="text-muted-foreground">{formatDateTime(record.occurredAt)}</span>
          <span className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {[record.method, record.channel, record.provider].filter(Boolean).join(" · ")}
            </span>
            <Badge variant={record.eventCode === "LOGIN_SUCCEEDED" ? "success" : "destructive"}>
              {i18n.t(record.eventCode === "LOGIN_SUCCEEDED"
                ? "console.users.detail.loginSuccess"
                : "console.users.detail.loginFailed")}
            </Badge>
          </span>
        </div>
      ))}
    </div>
  );
}

export function UserDetailDialog({
  onOpenChange,
  open,
  userId
}: Readonly<{
  onOpenChange: (open: boolean) => void;
  open: boolean;
  userId: string | null;
}>) {
  const { detail, error, loading } = useUserDetail(open ? userId : null);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-3xl">
        <DialogHeader>
          <DialogTitle>{i18n.t("console.users.detail.title")}</DialogTitle>
        </DialogHeader>
        {loading ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.users.table.loading")}
          </p>
        ) : error || detail === null ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.users.detail.loadFailed")}
          </p>
        ) : (
          <div className="flex flex-col gap-6">
            <Section title={i18n.t("console.users.detail.basic")}>
              <div className="grid grid-cols-1 gap-x-8 gap-y-3 md:grid-cols-2 lg:grid-cols-3">
                <Info label={i18n.t("console.users.table.id")}>{detail.id}</Info>
                <Info label={i18n.t("console.users.detail.loginName")}>{detail.loginName}</Info>
                <Info label={i18n.t("console.users.table.name")}>{detail.displayName ?? "—"}</Info>
                <Info label={i18n.t("console.users.filters.phone")}>{detail.phone ?? "—"}</Info>
                <Info label={i18n.t("console.users.filters.email")}>{detail.email ?? "—"}</Info>
                <Info label={i18n.t("console.users.filters.status")}>
                  <Badge variant={detail.status === "active" ? "success" : "destructive"}>
                    {i18n.t(detail.status === "active"
                      ? "console.users.filters.statusActive"
                      : "console.users.filters.statusDisabled")}
                  </Badge>
                </Info>
                <Info label={i18n.t("console.users.filters.source")}>
                  <Badge variant={detail.source === "sync" ? "outline" : "secondary"}>
                    {i18n.t(detail.source === "sync"
                      ? "console.users.filters.sourceSync"
                      : "console.users.filters.sourceBackend")}
                  </Badge>
                </Info>
                <Info label={i18n.t("console.users.detail.createdAt")}>
                  {detail.createdAt ? formatDateTime(detail.createdAt) : "—"}
                </Info>
                <Info label={i18n.t("console.users.detail.lastLoginAt")}>
                  {detail.lastLoginAt === null || detail.lastLoginAt === undefined
                    ? "—"
                    : formatDateTime(detail.lastLoginAt)}
                </Info>
                <Info label={i18n.t("console.users.detail.loginCount")}>
                  {i18n.formatNumber(Number(detail.loginCount))}
                </Info>
                <Info label={i18n.t("console.users.table.organizations")}>
                  {detail.organizations.length === 0
                    ? i18n.t("console.users.table.noOrganizations")
                    : detail.organizations.join(" / ")}
                </Info>
              </div>
            </Section>
            <Section title={i18n.t("console.users.detail.bindings")}>
              <UserBindingsSection bindings={detail.bindings} />
            </Section>
            <Section title={i18n.t("console.users.detail.recentLogins")}>
              <UserLoginsSection records={detail.recentLogins} />
            </Section>
          </div>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.users.detail.close")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}