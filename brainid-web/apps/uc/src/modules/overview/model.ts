import type {
  MfaStatus,
  PasskeyView,
  TrustedDevice,
  TrustedDevicePage,
  UcProfile,
  UcTokenPage
} from '../../utils/uc-api';

export type OverviewSnapshot = {
  profile: UcProfile | null;
  mfa: MfaStatus | null;
  passkeys: PasskeyView[] | null;
  devices: TrustedDevicePage | null;
  tokens: UcTokenPage | null;
};

export type OverviewLoad =
  | { status: 'loading' }
  | { status: 'failed' }
  | { status: 'ready'; snapshot: OverviewSnapshot; partial: boolean };

export function hasPartialData(snapshot: OverviewSnapshot): boolean {
  return (
    snapshot.profile === null ||
    snapshot.mfa === null ||
    snapshot.passkeys === null ||
    snapshot.devices === null ||
    snapshot.tokens === null
  );
}

export function isEntirelyFailed(snapshot: OverviewSnapshot): boolean {
  return (
    snapshot.profile === null &&
    snapshot.mfa === null &&
    snapshot.passkeys === null &&
    snapshot.devices === null &&
    snapshot.tokens === null
  );
}

export function profileInitial(profile: UcProfile): string {
  return (profile.displayName || profile.username || '?').slice(0, 1);
}

export function deviceName(device: TrustedDevice): string {
  return device.name || device.deviceId || '—';
}
