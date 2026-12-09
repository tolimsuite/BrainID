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
import { formatDateTime } from "../../../lib/format";
import { useApplicationDetail } from "../hooks/use-application-detail";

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

function InfoRow({ children, label }: Readonly<{ children: ReactNode; label: string }>) {
  return (
    <div className="grid grid-cols-[140px_1fr] gap-4 border-b border-border/60 px-3 py-2.5 text-sm last:border-0">
      <span className="text-muted-foreground">{label}</span>
      <span className="min-w-0 break-words">{children}</span>
    </div>
  );
}

export function ApplicationDetailDialog({
  applicationId,
  onOpenChange,
  open
}: Readonly<{
  applicationId: string | null;
  onOpenChange: (open: boolean) => void;
  open: boolean;
}>) {
  const { detail, error, loading } = useApplicationDetail(open ? applicationId : null);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-3xl">
        <DialogHeader>
          <DialogTitle>{i18n.t("console.applications.detail.title")}</DialogTitle>
        </DialogHeader>
        {loading ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.applications.table.loading")}
          </p>
        ) : error || detail === null ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.applications.detail.loadFailed")}
          </p>
        ) : (
          <div className="flex flex-col gap-6">
            <Section title={i18n.t("console.applications.detail.basic")}>
              <div className="rounded-lg border border-border">
                <InfoRow label={i18n.t("console.applications.detail.id")}>{detail.id}</InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.clientId")}>
                  {detail.clientId}
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.name")}>
                  <span className="flex items-center gap-2">
                    {detail.logo === null || detail.logo === undefined ? null : (
                      <img alt="" className="size-8 rounded-md object-cover" src={detail.logo} />
                    )}
                    {detail.name}
                  </span>
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.intro")}>
                  {detail.intro ?? "—"}
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.status")}>
                  <Badge variant={detail.status === "active" ? "success" : "destructive"}>
                    {i18n.t(detail.status === "active"
                      ? "console.applications.filters.statusActive"
                      : "console.applications.filters.statusDisabled")}
                  </Badge>
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.visibility")}>
                  {i18n.t(detail.isPublic
                    ? "console.applications.filters.visibilityPublic"
                    : "console.applications.filters.visibilityPrivate")}
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.createdAt")}>
                  {detail.createdAt ? formatDateTime(detail.createdAt) : "—"}
                </InfoRow>
              </div>
            </Section>
            <Section title={i18n.t("console.applications.detail.authorization")}>
              <div className="rounded-lg border border-border">
                <InfoRow label={i18n.t("console.applications.detail.secret")}>
                  <span className="text-warning">
                    {i18n.t("console.applications.detail.secretConfigured")}
                  </span>
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.homeUrl")}>
                  {detail.homeUrl ? (
                    <a
                      className="text-primary underline-offset-4 hover:underline"
                      href={detail.homeUrl}
                      rel="noreferrer"
                      target="_blank"
                    >
                      {detail.homeUrl}
                    </a>
                  ) : (
                    "—"
                  )}
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.redirects")}>
                  <span className="flex flex-col gap-1">
                    {detail.redirectUris.length === 0
                      ? "—"
                      : detail.redirectUris.map((uri) => (
                          <span className="text-success" key={uri}>
                            {uri}
                          </span>
                        ))}
                  </span>
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.oneKeyLoginUrl")}>
                  {detail.oneKeyLoginUrl ?? "—"}
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.push")}>
                  {detail.receivePush
                    ? `${i18n.t("console.applications.filters.pushYes")} · ${detail.pushUrl ?? "—"}`
                    : i18n.t("console.applications.filters.pushNo")}
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.directTicket")}>
                  {i18n.t(detail.directTicket
                    ? "console.applications.detail.enabled"
                    : "console.applications.detail.disabled")}
                </InfoRow>
                <InfoRow label={i18n.t("console.applications.detail.proxyCaptcha")}>
                  {i18n.t(detail.proxyCaptcha
                    ? "console.applications.detail.enabled"
                    : "console.applications.detail.disabled")}
                </InfoRow>
              </div>
            </Section>
          </div>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.applications.detail.close")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}