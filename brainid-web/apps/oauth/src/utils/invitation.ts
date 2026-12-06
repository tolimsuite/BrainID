export const INVITATION_PASSWORD_MIN_LENGTH = 8;

export type InvitationFormErrorKey = 'passwordRequired' | 'passwordTooShort' | 'passwordMismatch';

export function readInvitationToken(search: string): string {
  return new URLSearchParams(search).get('token')?.trim() ?? '';
}

export function validateInvitationForm(
  password: string,
  confirmPassword: string
): InvitationFormErrorKey | null {
  if (!password) {
    return 'passwordRequired';
  }
  if (password.length < INVITATION_PASSWORD_MIN_LENGTH) {
    return 'passwordTooShort';
  }
  if (password !== confirmPassword) {
    return 'passwordMismatch';
  }
  return null;
}
