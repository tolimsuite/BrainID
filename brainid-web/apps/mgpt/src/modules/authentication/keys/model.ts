export const KEY_PURPOSES = ['oauth', 'saml'] as const;
export const KEY_ALGORITHMS = ['RS256', 'RS384', 'RS512', 'ES256'] as const;

export interface RotateKeyForm {
  purpose: string;
  algorithm: string;
  name: string;
}

export const DEFAULT_ROTATE_KEY_FORM: RotateKeyForm = {
  purpose: 'oauth',
  algorithm: 'RS256',
  name: ''
};

export type SigningKeyStatusTone = 'success' | 'warning' | 'danger';

export function signingKeyStatusTone(status: string): SigningKeyStatusTone {
  return status === 'ACTIVE' ? 'success' : status === 'RETIRED' ? 'warning' : 'danger';
}
