import type { TenantMemberView } from "@brainid/api-client";
import { Button, Input, toast } from "@brainid/share-ui";
import { useState } from "react";

import { Panel } from "../../../../components/charts/panel";
import { Modal } from "../../../../components/modal";
import { i18n } from "../../../../i18n";
import { tenantsApi } from "../../../../lib/tenants";
import { memberStatusLabel } from "../model";

interface MembersPanelProps {
  members: TenantMemberView[];
  onChanged: () => void;
  tenantId: string;
}

export function MembersPanel({ members, onChanged, tenantId }: Readonly<MembersPanelProps>) {
  const [loginName, setLoginName] = useState("");
  const [busy, setBusy] = useState(false);
  const [removing, setRemoving] = useState<TenantMemberView | null>(null);

  async function add() {
    if (loginName.trim() === "") {
      toast.error(i18n.t("console.tenantConfig.members.loginNameRequired"));
      return;
    }
    setBusy(true);
    try {
      await tenantsApi.addTenantMember({
        id: tenantId,
        tenantMemberAddRequest: { loginName: loginName.trim() }
      });
      toast.success(i18n.t("console.tenantConfig.members.added"));
      setLoginName("");
      onChanged();
    } catch {
      toast.error(i18n.t("console.tenantConfig.members.addFailed"));
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    if (!removing) {
      return;
    }
    setBusy(true);
    try {
      await tenantsApi.removeTenantMember({ id: tenantId, accountId: removing.accountId });
      toast.success(i18n.t("console.tenantConfig.members.removed"));
      setRemoving(null);
      onChanged();
    } catch {
      toast.error(i18n.t("console.tenantConfig.members.removeFailed"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Panel
      description={i18n.t("console.tenantConfig.members.description")}
      title={i18n.t("console.tenantConfig.members.title")}
    >
      <div className="flex flex-wrap items-end gap-2">
        <label className="flex min-w-64 flex-1 flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.members.loginName")}
          </span>
          <Input
            name="loginName"
            placeholder={i18n.t("console.tenantConfig.members.loginNamePlaceholder")}
            value={loginName}
            onChange={(event) => setLoginName(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") {
                void add();
              }
            }}
          />
        </label>
        <Button disabled={busy} size="sm" type="button" onClick={() => void add()}>
          {i18n.t("console.tenantConfig.members.add")}
        </Button>
      </div>

      <div className="mt-4 overflow-x-auto">
        <table className="w-full min-w-[640px] border-collapse text-sm">
          <thead className="bg-muted/50 text-left text-xs text-muted-foreground">
            <tr>
              <th className="px-3 py-2.5 font-medium">
                {i18n.t("console.tenantConfig.members.loginName")}
              </th>
              <th className="px-3 py-2.5 font-medium">
                {i18n.t("console.tenantConfig.members.displayName")}
              </th>
              <th className="px-3 py-2.5 font-medium">
                {i18n.t("console.tenantConfig.members.status")}
              </th>
              <th className="px-3 py-2.5 font-medium">
                {i18n.t("console.tenantConfig.members.addedAt")}
              </th>
              <th className="px-3 py-2.5 font-medium">
                {i18n.t("console.tenantConfig.members.actions")}
              </th>
            </tr>
          </thead>
          <tbody>
            {members.length === 0 ? (
              <tr>
                <td className="px-3 py-8 text-center text-sm text-muted-foreground" colSpan={5}>
                  {i18n.t("console.tenantConfig.members.empty")}
                </td>
              </tr>
            ) : (
              members.map((member) => (
                <tr className="border-b border-border/60 last:border-0" key={member.accountId}>
                  <td className="px-3 py-2.5">
                    <p className="font-medium">{member.loginName}</p>
                    <p className="text-[11px] text-muted-foreground">#{member.accountId}</p>
                  </td>
                  <td className="px-3 py-2.5 text-muted-foreground">
                    {member.displayName ?? "—"}
                  </td>
                  <td className="px-3 py-2.5">
                    <span
                      className={
                        member.status === "active"
                          ? "rounded-full bg-success/10 px-2 py-0.5 text-xs font-medium text-success"
                          : "rounded-full bg-muted px-2 py-0.5 text-xs font-medium text-muted-foreground"
                      }
                    >
                      {memberStatusLabel(member)}
                    </span>
                  </td>
                  <td className="px-3 py-2.5 text-xs text-muted-foreground">
                    {i18n.formatDate(member.createdAt, {
                      year: "numeric",
                      month: "2-digit",
                      day: "2-digit"
                    })}
                  </td>
                  <td className="px-3 py-2.5 text-xs">
                    <button
                      className="font-medium text-destructive outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50"
                      type="button"
                      onClick={() => setRemoving(member)}
                    >
                      {i18n.t("console.tenantConfig.members.remove")}
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {removing ? (
        <Modal
          title={i18n.t("console.tenantConfig.members.removeTitle")}
          onClose={() => setRemoving(null)}
        >
          <p className="text-sm text-muted-foreground">
            {i18n.t("console.tenantConfig.members.removeMessage", {
              name: removing.loginName
            })}
          </p>
          <div className="mt-5 flex items-center justify-end gap-2">
            <Button
              disabled={busy}
              size="sm"
              type="button"
              variant="outline"
              onClick={() => setRemoving(null)}
            >
              {i18n.t("console.tenantConfig.members.cancel")}
            </Button>
            <Button
              disabled={busy}
              size="sm"
              type="button"
              variant="destructive"
              onClick={() => void remove()}
            >
              {i18n.t("console.tenantConfig.members.confirm")}
            </Button>
          </div>
        </Modal>
      ) : null}
    </Panel>
  );
}