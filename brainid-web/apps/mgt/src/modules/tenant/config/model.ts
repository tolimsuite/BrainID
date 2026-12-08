import type { TenantMemberView, TenantProfileResponse } from "@brainid/api-client";

import { i18n } from "../../../i18n";

export function stringValue(map: Record<string, unknown>, key: string): string {
  const value = map[key];
  return typeof value === "string" ? value : "";
}

export function numberText(map: Record<string, unknown>, key: string): string {
  const value = map[key];
  return typeof value === "number" ? String(value) : "";
}

export function withString(
  map: Record<string, unknown>,
  key: string,
  value: string
): Record<string, unknown> {
  const next = { ...map };
  const trimmed = value.trim();
  if (trimmed === "") {
    delete next[key];
  } else {
    next[key] = trimmed;
  }
  return next;
}

export function withNumber(
  map: Record<string, unknown>,
  key: string,
  value: string
): Record<string, unknown> {
  const next = { ...map };
  const trimmed = value.trim();
  if (trimmed === "") {
    delete next[key];
  } else {
    next[key] = Number(trimmed);
  }
  return next;
}

export function memberStatusLabel(member: TenantMemberView): string {
  return i18n.t(`console.tenants.status.${member.status}`);
}

export function profileOf(value: TenantProfileResponse): {
  branding: Record<string, unknown>;
  quota: Record<string, unknown>;
  settings: Record<string, unknown>;
} {
  return {
    branding: value.branding as Record<string, unknown>,
    quota: value.quota as Record<string, unknown>,
    settings: value.settings as Record<string, unknown>
  };
}