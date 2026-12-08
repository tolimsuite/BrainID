import type { TenantProfileResponse, TenantUpdateRequestStatusEnum } from "@brainid/api-client";
import { Button, Input, Select, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { Panel } from "../../../../components/charts/panel";
import { i18n } from "../../../../i18n";
import { tenantsApi } from "../../../../lib/tenants";
import { profileOf, stringValue, withString } from "../model";

interface BasicPanelProps {
  onSaved: () => void;
  profile: TenantProfileResponse;
}

export function BasicPanel({ onSaved, profile }: Readonly<BasicPanelProps>) {
  const { settings } = profileOf(profile);
  const [name, setName] = useState(profile.name);
  const [status, setStatus] = useState(profile.status);
  const [contactName, setContactName] = useState(stringValue(settings, "contactName"));
  const [contactEmail, setContactEmail] = useState(stringValue(settings, "contactEmail"));
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    setName(profile.name);
    setStatus(profile.status);
    setContactName(stringValue(profileOf(profile).settings, "contactName"));
    setContactEmail(stringValue(profileOf(profile).settings, "contactEmail"));
  }, [profile]);

  async function save() {
    if (name.trim() === "") {
      toast.error(i18n.t("console.tenantConfig.basic.nameRequired"));
      return;
    }
    setBusy(true);
    try {
      await tenantsApi.updateTenant({
        id: profile.id,
        tenantUpdateRequest: { name: name.trim(), status: status as TenantUpdateRequestStatusEnum }
      });
      let nextSettings = withString(profileOf(profile).settings, "contactName", contactName);
      nextSettings = withString(nextSettings, "contactEmail", contactEmail);
      await tenantsApi.updateTenantProfile({
        id: profile.id,
        tenantProfileUpdateRequest: {
          branding: profileOf(profile).branding,
          settings: nextSettings,
          quota: profileOf(profile).quota
        }
      });
      toast.success(i18n.t("console.tenantConfig.basic.saved"));
      onSaved();
    } catch {
      toast.error(i18n.t("console.tenantConfig.basic.failed"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Panel title={i18n.t("console.tenantConfig.basic.title")}>
      <div className="grid gap-4 md:grid-cols-2">
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.basic.name")}
          </span>
          <Input name="name" value={name} onChange={(event) => setName(event.target.value)} />
        </label>
        <div className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.basic.status")}
          </span>
          <Select
            ariaLabel={i18n.t("console.tenantConfig.basic.status")}
            value={status}
            onValueChange={setStatus}
            options={[
              { value: "active", label: i18n.t("console.tenants.status.active") },
              { value: "disabled", label: i18n.t("console.tenants.status.disabled") }
            ]}
          />
        </div>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.basic.contactName")}
          </span>
          <Input
            name="contactName"
            value={contactName}
            onChange={(event) => setContactName(event.target.value)}
          />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.basic.contactEmail")}
          </span>
          <Input
            name="contactEmail"
            type="email"
            value={contactEmail}
            onChange={(event) => setContactEmail(event.target.value)}
          />
        </label>
      </div>
      <div className="mt-4">
        <Button disabled={busy} size="sm" type="button" onClick={() => void save()}>
          {i18n.t("console.tenantConfig.basic.save")}
        </Button>
      </div>
    </Panel>
  );
}