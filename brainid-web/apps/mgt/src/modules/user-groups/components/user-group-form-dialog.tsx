import type { UserGroupNode } from "@brainid/api-client";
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
import { groupsApi } from "../../../lib/user-groups";

export type UserGroupFormMode = "create" | "edit";

export function UserGroupFormDialog({
  group,
  mode,
  onOpenChange,
  onSaved,
  open
}: Readonly<{
  group: UserGroupNode | null;
  mode: UserGroupFormMode;
  onOpenChange: (open: boolean) => void;
  onSaved: () => void;
  open: boolean;
}>) {
  const nameId = useId();
  const codeId = useId();
  const [name, setName] = useState("");
  const [code, setCode] = useState("");
  const [status, setStatus] = useState<"normal" | "disabled">("normal");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) {
      return;
    }
    setName(group?.name ?? "");
    setCode(group?.code ?? "");
    setStatus(group?.status ?? "normal");
  }, [open, group]);

  async function save() {
    if (name.trim() === "") {
      toast.error(i18n.t("console.userGroups.form.nameRequired"));
      return;
    }
    if (code.trim() === "") {
      toast.error(i18n.t("console.userGroups.form.codeRequired"));
      return;
    }
    if (!/^[A-Za-z0-9_-]{1,64}$/.test(code.trim())) {
      toast.error(i18n.t("console.userGroups.form.invalidCode"));
      return;
    }
    setBusy(true);
    try {
      if (mode === "create") {
        await groupsApi.createUserGroup({
          userGroupCreateRequest: { code: code.trim(), name: name.trim(), status }
        });
        toast.success(i18n.t("console.userGroups.form.created"));
      } else if (group !== null) {
        await groupsApi.updateUserGroup({
          id: group.id,
          userGroupUpdateRequest: { code: code.trim(), name: name.trim(), status }
        });
        toast.success(i18n.t("console.userGroups.form.updated"));
      }
      onSaved();
      onOpenChange(false);
    } catch {
      toast.error(i18n.t("console.userGroups.form.failed"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{i18n.t(mode === "create"
            ? "console.userGroups.form.createTitle"
            : "console.userGroups.form.editTitle")}
          </DialogTitle>
        </DialogHeader>
        <FieldGroup>
          <Field>
            <FieldLabel htmlFor={nameId}>{i18n.t("console.userGroups.form.name")}</FieldLabel>
            <Input
              id={nameId}
              placeholder={i18n.t("console.userGroups.form.namePlaceholder")}
              value={name}
              onChange={(event) => setName(event.target.value)}
            />
          </Field>
          <Field>
            <FieldLabel htmlFor={codeId}>{i18n.t("console.userGroups.form.code")}</FieldLabel>
            <Input
              id={codeId}
              placeholder={i18n.t("console.userGroups.form.codePlaceholder")}
              value={code}
              onChange={(event) => setCode(event.target.value)}
            />
          </Field>
          <Field>
            <FieldLabel>{i18n.t("console.userGroups.form.status")}</FieldLabel>
            <ToggleGroup
              aria-label={i18n.t("console.userGroups.form.status")}
              deselectable={false}
              value={[status]}
              onValueChange={(values) =>
                setStatus((values[0] as "normal" | "disabled" | undefined) ?? "normal")}
            >
              <ToggleGroupItem size="sm" value="normal">
                {i18n.t("console.userGroups.filters.statusNormal")}
              </ToggleGroupItem>
              <ToggleGroupItem size="sm" value="disabled">
                {i18n.t("console.userGroups.filters.statusDisabled")}
              </ToggleGroupItem>
            </ToggleGroup>
          </Field>
        </FieldGroup>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.userGroups.form.cancel")}
          </Button>
          <Button disabled={busy} type="button" onClick={() => void save()}>
            {busy ? i18n.t("console.userGroups.form.saving") : i18n.t("console.userGroups.form.save")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}