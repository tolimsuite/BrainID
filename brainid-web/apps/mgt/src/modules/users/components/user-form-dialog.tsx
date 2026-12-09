import type { UserSummary } from "@brainid/api-client";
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
  toast
} from "@brainid/share-ui";
import { useEffect, useId, useState } from "react";

import { i18n } from "../../../i18n";
import { usersApi } from "../../../lib/users";

export type UserFormMode = "create" | "edit" | "password";

export function UserFormDialog({
  mode,
  onOpenChange,
  onSaved,
  open,
  user
}: Readonly<{
  mode: UserFormMode;
  onOpenChange: (open: boolean) => void;
  onSaved: () => void;
  open: boolean;
  user: UserSummary | null;
}>) {
  const loginNameId = useId();
  const displayNameId = useId();
  const passwordId = useId();
  const [loginName, setLoginName] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) {
      return;
    }
    setLoginName("");
    setDisplayName(user?.displayName ?? "");
    setPassword("");
  }, [open, user]);

  const title = mode === "create"
    ? i18n.t("console.users.form.createTitle")
    : mode === "edit"
      ? i18n.t("console.users.form.editTitle")
      : i18n.t("console.users.form.passwordTitle");

  async function save() {
    if (mode === "create" && loginName.trim() === "") {
      toast.error(i18n.t("console.users.form.loginNameRequired"));
      return;
    }
    if (mode !== "password" && displayName.trim() === "") {
      toast.error(i18n.t("console.users.form.displayNameRequired"));
      return;
    }
    if (password === "") {
      toast.error(i18n.t("console.users.form.passwordRequired"));
      return;
    }
    setBusy(true);
    try {
      if (mode === "create") {
        await usersApi.createUser({
          userCreateRequest: {
            displayName: displayName.trim(),
            loginName: loginName.trim(),
            password
          }
        });
        toast.success(i18n.t("console.users.form.created"));
      } else if (mode === "edit" && user !== null) {
        await usersApi.updateUserProfile({
          id: user.id,
          userProfileUpdateRequest: { displayName: displayName.trim() }
        });
        toast.success(i18n.t("console.users.form.updated"));
      } else if (user !== null) {
        await usersApi.resetUserPassword({
          id: user.id,
          userPasswordRequest: { password }
        });
        toast.success(i18n.t("console.users.form.passwordUpdated"));
      }
      onSaved();
      onOpenChange(false);
    } catch {
      toast.error(i18n.t("console.users.form.failed"));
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
        <FieldGroup>
          {mode === "create" ? (
            <Field>
              <FieldLabel htmlFor={loginNameId}>
                {i18n.t("console.users.form.loginName")}
              </FieldLabel>
              <Input
                id={loginNameId}
                placeholder={i18n.t("console.users.form.loginNamePlaceholder")}
                value={loginName}
                onChange={(event) => setLoginName(event.target.value)}
              />
            </Field>
          ) : null}
          {mode !== "password" ? (
            <Field>
              <FieldLabel htmlFor={displayNameId}>
                {i18n.t("console.users.form.displayName")}
              </FieldLabel>
              <Input
                id={displayNameId}
                placeholder={i18n.t("console.users.form.displayNamePlaceholder")}
                value={displayName}
                onChange={(event) => setDisplayName(event.target.value)}
              />
            </Field>
          ) : null}
          {mode !== "edit" ? (
            <Field>
              <FieldLabel htmlFor={passwordId}>
                {i18n.t(mode === "create"
                  ? "console.users.form.password"
                  : "console.users.form.newPassword")}
              </FieldLabel>
              <Input
                autoComplete="new-password"
                id={passwordId}
                placeholder={i18n.t(mode === "create"
                  ? "console.users.form.passwordPlaceholder"
                  : "console.users.form.newPasswordPlaceholder")}
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
              />
            </Field>
          ) : null}
        </FieldGroup>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.users.form.cancel")}
          </Button>
          <Button disabled={busy} type="button" onClick={() => void save()}>
            {busy ? i18n.t("console.users.form.saving") : i18n.t("console.users.form.save")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}