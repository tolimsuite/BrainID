import type { AppPasswordFailure } from '../../utils/validation';

export type AppPasswordFormValues = {
  oldPassword: string;
  newPassword: string;
  confirmPassword: string;
};

export const emptyAppPasswordForm: AppPasswordFormValues = {
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
};

export const APP_PASSWORD_ERROR_KEYS: Record<AppPasswordFailure, string> = {
  required: 'appPassword.formRequired',
  tooShort: 'appPassword.formTooShort',
  tooLong: 'appPassword.formTooLong',
  mismatch: 'appPassword.formMismatch'
};
