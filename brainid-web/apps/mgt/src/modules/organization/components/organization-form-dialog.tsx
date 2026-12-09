import type { OrganizationNode } from "@brainid/api-client";
import {
  Button,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  ToggleGroup,
  ToggleGroupItem,
  toast
} from "@brainid/share-ui";
import { useEffect, useId, useState } from "react";

import { i18n } from "../../../i18n";
import { formatDateTime } from "../../../lib/format";
import { organizationsApi } from "../../../lib/organizations";
import type { OrganizationStatusValue } from "../model";

export type OrganizationDialogMode = "create" | "edit" | "detail";

const STATUS_OPTIONS: readonly { labelKey: string; value: OrganizationStatusValue }[] = [
  { labelKey: "console.organization.filters.statusNormal", value: "normal" },
  { labelKey: "console.organization.filters.statusDisabled", value: "disabled" },
  { labelKey: "console.organization.filters.statusInherit", value: "inherit" }
];

export function OrganizationFormDialog({
  organization,
  mode,
  onOpenChange,
  onSaved,
  open,
  parent
}: Readonly<{
  organization: OrganizationNode | null;
  mode: OrganizationDialogMode;
  onOpenChange: (open: boolean) => void;
  onSaved: () => void;
  open: boolean;
  parent: OrganizationNode | null;
}>) {
  const nameId = useId();
  const codeId = useId();
  const [name, setName] = useState("");
  const [code, setCode] = useState("");
  const [status, setStatus] = useState<OrganizationStatusValue>("inherit");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) {
      return;
    }
    setName(organization?.name ?? "");
    setCode(organization?.code ?? "");
    setStatus((organization?.status as OrganizationStatusValue | undefined) ?? "inherit");
  }, [open, organization]);

  const title = mode === "detail"
    ? i18n.t("console.organization.form.detailTitle")
    : mode === "edit"
      ? i18n.t("console.organization.form.editTitle")
      : parent === null
        ? i18n.t("console.organization.form.createTitle")
        : i18n.t("console.organization.form.createChildTitle");

  async function save() {
    if (name.trim() === "") {
      toast.error(i18n.t("console.organization.form.nameRequired"));
      return;
    }
    if (code.trim() === "") {
      toast.error(i18n.t("console.organization.form.codeRequired"));
      return;
    }
    if (!/^[A-Za-z0-9_-]{1,64}$/.test(code.trim())) {
      toast.error(i18n.t("console.organization.form.invalidCode"));
      return;
    }
    setBusy(true);
    try {
      if (mode === "create") {
        await organizationsApi.createOrganization({
          organizationCreateRequest: {
            code: code.trim(),
            name: name.trim(),
            parentId: parent?.id,
            status
          }
        });
        toast.success(i18n.t("console.organization.form.created"));
      } else if (organization !== null) {
        await organizationsApi.updateOrganization({
          organizationUpdateRequest: {
            code: code.trim(),
            name: name.trim(),
            status
          },
          id: organization.id
        });
        toast.success(i18n.t("console.organization.form.updated"));
      }
      onSaved();
      onOpenChange(false);
    } catch {
      toast.error(i18n.t("console.organization.form.failed"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
        </DialogHeader>
        {mode === "detail" && organization !== null ? (
          <div className="flex flex-col gap-3 text-sm">
            <DetailRow
              label={i18n.t("console.organization.form.name")}
              value={organization.name}
            />
            <DetailRow
              label={i18n.t("console.organization.form.code")}
              value={organization.code}
            />
            <DetailRow
              label={i18n.t("console.organization.form.status")}
              value={i18n.t(`console.organization.filters.status${capitalize(organization.effectiveStatus)}`)}
            />
            <DetailRow
              label={i18n.t("console.organization.form.parent")}
              value={parent?.name ?? i18n.t("console.organization.form.rootParent")}
            />
            <DetailRow
              label={i18n.t("console.organization.form.memberCount")}
              value={String(i18n.formatNumber(Number(organization.memberCount)))}
            />
            <DetailRow
              label={i18n.t("console.organization.form.createdAt")}
              value={organization.createdAt ? formatDateTime(organization.createdAt) : "—"}
            />
            <DetailRow
              label={i18n.t("console.organization.form.updatedAt")}
              value={organization.updatedAt ? formatDateTime(organization.updatedAt) : "—"}
            />
            <DialogFooter className="mt-2">
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                {i18n.t("console.organization.form.close")}
              </Button>
            </DialogFooter>
          </div>
        ) : (
          <>
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor={nameId}>
                  {i18n.t("console.organization.form.name")}
                </FieldLabel>
                <Input
                  id={nameId}
                  placeholder={i18n.t("console.organization.form.namePlaceholder")}
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor={codeId}>
                  {i18n.t("console.organization.form.code")}
                </FieldLabel>
                <Input
                  id={codeId}
                  placeholder={i18n.t("console.organization.form.codePlaceholder")}
                  value={code}
                  onChange={(event) => setCode(event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel>{i18n.t("console.organization.form.status")}</FieldLabel>
                <ToggleGroup
                  aria-label={i18n.t("console.organization.form.status")}
                  deselectable={false}
                  value={[status]}
                  onValueChange={(values) =>
                    setStatus((values[0] as OrganizationStatusValue | undefined) ?? "inherit")
                  }
                >
                  {STATUS_OPTIONS.map((option) => (
                    <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                      {i18n.t(option.labelKey)}
                    </ToggleGroupItem>
                  ))}
                </ToggleGroup>
              </Field>
              <Field>
                <FieldLabel>{i18n.t("console.organization.form.parent")}</FieldLabel>
                <p className="text-sm text-muted-foreground">
                  {parent?.name ?? i18n.t("console.organization.form.rootParent")}
                </p>
              </Field>
            </FieldGroup>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                {i18n.t("console.organization.form.cancel")}
              </Button>
              <Button disabled={busy} type="button" onClick={() => void save()}>
                {busy
                  ? i18n.t("console.organization.form.saving")
                  : i18n.t("console.organization.form.save")}
              </Button>
            </DialogFooter>
          </>
        )}
      </DialogContent>
    </Dialog>
  );
}

function DetailRow({ label, value }: Readonly<{ label: string; value: string }>) {
  return (
    <div className="flex items-start justify-between gap-4 border-b border-border/60 pb-2 last:border-0">
      <span className="shrink-0 text-muted-foreground">{label}</span>
      <span className="min-w-0 text-right break-words">{value}</span>
    </div>
  );
}

function capitalize(value: string): string {
  return value.charAt(0).toUpperCase() + value.slice(1);
}