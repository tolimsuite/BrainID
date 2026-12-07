import type { SiemTargetView } from '../../../services/siem';

export const PAGE_SIZES = [10, 20, 50];
export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 0;
export const FACILITY_LIMIT = 23;

export type FormState = {
  id?: string;
  name: string;
  host: string;
  port: string;
  protocol: string;
  format: string;
  facility: string;
  tls: boolean;
  status: string;
};

export function emptyForm(): FormState {
  return {
    name: '',
    host: '',
    port: '514',
    protocol: 'UDP',
    format: 'RFC5424',
    facility: '1',
    tls: false,
    status: String(STATUS_ACTIVE)
  };
}

export function toForm(target: SiemTargetView): FormState {
  return {
    id: target.id,
    name: target.name ?? '',
    host: target.host ?? '',
    port: String(target.port ?? 514),
    protocol: target.protocol ?? 'UDP',
    format: target.format ?? 'RFC5424',
    facility: String(target.facility ?? 1),
    tls: Boolean(target.tls),
    status: String(target.status ?? STATUS_ACTIVE)
  };
}
