export type IdentityStatusTone = 'success' | 'danger' | 'warning' | 'neutral';

const STATUS_TONES = {
  verified: 'success',
  failed: 'danger',
  pending: 'warning'
} as const;

const STATUS_LABEL_KEYS = {
  verified: 'identity.statusVerified',
  failed: 'identity.statusFailed',
  pending: 'identity.statusPending'
} as const;

type IdentityStatus = keyof typeof STATUS_TONES;

function isIdentityStatus(status: string | undefined): status is IdentityStatus {
  return status === 'verified' || status === 'failed' || status === 'pending';
}

export function identityStatusTone(status: string | undefined): IdentityStatusTone {
  return isIdentityStatus(status) ? STATUS_TONES[status] : 'neutral';
}

export function identityStatusLabelKey(status: string | undefined): string | null {
  return isIdentityStatus(status) ? STATUS_LABEL_KEYS[status] : null;
}
