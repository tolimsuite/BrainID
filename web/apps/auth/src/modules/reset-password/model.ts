import { resolveRedirectQuery } from '../../utils/redirect';

export type PasswordResetContinuation =
  | { kind: 'redirect'; url: string }
  | { kind: 'continue' };

export function resolvePasswordResetContinuation(search: string): PasswordResetContinuation {
  const redirect = resolveRedirectQuery(search);
  return redirect ? { kind: 'redirect', url: redirect } : { kind: 'continue' };
}
