import type { TrustedDevice } from '../../utils/uc-api';

export const DEVICES_PAGE_SIZE = 10;

export const DEVICE_SEARCH_DEBOUNCE_MS = 300;

export type DeviceStateFilter = 'ALL' | 'TRUSTED' | 'REVOKED' | 'UNTRUSTED';

export type DeviceFilters = {
  q: string;
  state: DeviceStateFilter;
};

export const emptyDeviceFilters: DeviceFilters = { q: '', state: 'ALL' };

type TrustTone = 'success' | 'danger' | 'neutral';

export function deviceLabel(device: TrustedDevice): string {
  return device.name || device.deviceId || '—';
}

export function trustMeta(state: string | undefined): { tone: TrustTone; labelKey: string } {
  if (state === 'trusted') {
    return { tone: 'success', labelKey: 'devices.stateTrusted' };
  }
  if (state === 'revoked') {
    return { tone: 'danger', labelKey: 'devices.stateRevoked' };
  }
  return { tone: 'neutral', labelKey: 'devices.stateUntrusted' };
}
