import { Button, Input, toast } from "@brainid/share-ui";
import { useState } from "react";

import { Modal } from "../../../../components/modal";
import { i18n } from "../../../../i18n";
import { tenantsApi } from "../../../../lib/tenants";

interface CreateTenantDialogProps {
  onClose: () => void;
  onCreated: () => void;
}

export function CreateTenantDialog({ onClose, onCreated }: Readonly<CreateTenantDialogProps>) {
  const [code, setCode] = useState("");
  const [name, setName] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit() {
    const normalizedCode = code.trim().toLowerCase();
    if (!/^[a-z][a-z0-9_-]{1,63}$/.test(normalizedCode)) {
      toast.error(i18n.t("console.tenants.createDialog.invalidCode"));
      return;
    }
    if (name.trim() === "") {
      toast.error(i18n.t("console.tenants.createDialog.nameRequired"));
      return;
    }
    setBusy(true);
    try {
      await tenantsApi.createTenant({
        tenantCreateRequest: { code: normalizedCode, name: name.trim() }
      });
      toast.success(i18n.t("console.tenants.createDialog.created"));
      onCreated();
      onClose();
    } catch {
      toast.error(i18n.t("console.tenants.createDialog.failed"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title={i18n.t("console.tenants.createDialog.title")} onClose={onClose}>
      <div className="flex flex-col gap-4">
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenants.createDialog.code")}
          </span>
          <Input
            autoComplete="off"
            name="code"
            placeholder={i18n.t("console.tenants.createDialog.codePlaceholder")}
            value={code}
            onChange={(event) => setCode(event.target.value)}
          />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenants.createDialog.name")}
          </span>
          <Input
            name="name"
            placeholder={i18n.t("console.tenants.createDialog.namePlaceholder")}
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
        </label>
      </div>
      <div className="mt-5 flex items-center justify-end gap-2">
        <Button disabled={busy} size="sm" type="button" variant="outline" onClick={onClose}>
          {i18n.t("console.tenants.createDialog.cancel")}
        </Button>
        <Button disabled={busy} size="sm" type="button" onClick={() => void submit()}>
          {i18n.t("console.tenants.createDialog.submit")}
        </Button>
      </div>
    </Modal>
  );
}