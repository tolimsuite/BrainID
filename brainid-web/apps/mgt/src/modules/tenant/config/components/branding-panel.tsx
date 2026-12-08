import type { TenantProfileResponse } from "@brainid/api-client";
import { Button, Input, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { Panel } from "../../../../components/charts/panel";
import { i18n } from "../../../../i18n";
import { tenantsApi } from "../../../../lib/tenants";
import { numberText, profileOf, stringValue, withNumber, withString } from "../model";

interface BrandingPanelProps {
  onSaved: () => void;
  profile: TenantProfileResponse;
}

const COLOR = /^#[0-9a-fA-F]{6}$/;

export function BrandingPanel({ onSaved, profile }: Readonly<BrandingPanelProps>) {
  const { branding, quota } = profileOf(profile);
  const [title, setTitle] = useState(stringValue(branding, "title"));
  const [logoUrl, setLogoUrl] = useState(stringValue(branding, "logoUrl"));
  const [primaryColor, setPrimaryColor] = useState(stringValue(branding, "primaryColor"));
  const [maxMembers, setMaxMembers] = useState(numberText(quota, "maxMembers"));
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const current = profileOf(profile);
    setTitle(stringValue(current.branding, "title"));
    setLogoUrl(stringValue(current.branding, "logoUrl"));
    setPrimaryColor(stringValue(current.branding, "primaryColor"));
    setMaxMembers(numberText(current.quota, "maxMembers"));
  }, [profile]);

  async function save() {
    if (primaryColor.trim() !== "" && !COLOR.test(primaryColor.trim())) {
      toast.error(i18n.t("console.tenantConfig.branding.invalidColor"));
      return;
    }
    if (maxMembers.trim() !== "") {
      const value = Number(maxMembers.trim());
      if (!Number.isInteger(value) || value < 1 || value > 1_000_000) {
        toast.error(i18n.t("console.tenantConfig.branding.invalidMaxMembers"));
        return;
      }
    }
    setBusy(true);
    try {
      let nextBranding = withString(profileOf(profile).branding, "title", title);
      nextBranding = withString(nextBranding, "logoUrl", logoUrl);
      nextBranding = withString(nextBranding, "primaryColor", primaryColor);
      const nextQuota = withNumber(profileOf(profile).quota, "maxMembers", maxMembers);
      await tenantsApi.updateTenantProfile({
        id: profile.id,
        tenantProfileUpdateRequest: {
          branding: nextBranding,
          settings: profileOf(profile).settings,
          quota: nextQuota
        }
      });
      toast.success(i18n.t("console.tenantConfig.branding.saved"));
      onSaved();
    } catch {
      toast.error(i18n.t("console.tenantConfig.branding.failed"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Panel
      description={i18n.t("console.tenantConfig.branding.description")}
      title={i18n.t("console.tenantConfig.branding.title")}
    >
      <div className="grid gap-4 md:grid-cols-2">
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.branding.titleLabel")}
          </span>
          <Input
            name="title"
            placeholder={i18n.t("console.tenantConfig.branding.titlePlaceholder")}
            value={title}
            onChange={(event) => setTitle(event.target.value)}
          />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.branding.logoUrl")}
          </span>
          <Input
            name="logoUrl"
            placeholder={i18n.t("console.tenantConfig.branding.logoUrlPlaceholder")}
            value={logoUrl}
            onChange={(event) => setLogoUrl(event.target.value)}
          />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.branding.primaryColor")}
          </span>
          <div className="flex items-center gap-2">
            <Input
              name="primaryColor"
              placeholder={i18n.t("console.tenantConfig.branding.primaryColorPlaceholder")}
              value={primaryColor}
              onChange={(event) => setPrimaryColor(event.target.value)}
            />
            <span
              aria-hidden="true"
              className="size-9 shrink-0 rounded-md border border-border"
              style={{ backgroundColor: COLOR.test(primaryColor) ? primaryColor : "transparent" }}
            />
          </div>
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            {i18n.t("console.tenantConfig.branding.maxMembers")}
          </span>
          <Input
            inputMode="numeric"
            name="maxMembers"
            placeholder={i18n.t("console.tenantConfig.branding.maxMembersPlaceholder")}
            value={maxMembers}
            onChange={(event) => setMaxMembers(event.target.value)}
          />
        </label>
      </div>
      <div className="mt-4">
        <Button disabled={busy} size="sm" type="button" onClick={() => void save()}>
          {i18n.t("console.tenantConfig.branding.save")}
        </Button>
      </div>
    </Panel>
  );
}