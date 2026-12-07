import type { PasswordPolicy } from '@brainid/api-client';

export type PasswordPolicyForm = {
  minLength: string;
  maxLength: string;
  lowerCase: string;
  upperCase: string;
  digits: string;
  specialChar: string;
  attempts: string;
  duration: string;
  expiration: string;
  history: string;
  occurances: string;
  username: boolean;
  alphabetical: boolean;
  numerical: boolean;
  qwerty: boolean;
  dictionary: boolean;
};

export type PasswordPolicyFormChange = <K extends keyof PasswordPolicyForm>(
  key: K,
  value: PasswordPolicyForm[K]
) => void;

export function emptyPasswordPolicyForm(): PasswordPolicyForm {
  return {
    minLength: '8',
    maxLength: '32',
    lowerCase: '1',
    upperCase: '1',
    digits: '1',
    specialChar: '1',
    attempts: '5',
    duration: '30',
    expiration: '90',
    history: '0',
    occurances: '0',
    username: false,
    alphabetical: false,
    numerical: false,
    qwerty: false,
    dictionary: false
  };
}

export function toPasswordPolicyForm(policy: PasswordPolicy): PasswordPolicyForm {
  return {
    minLength: String(policy.minLength ?? 0),
    maxLength: String(policy.maxLength ?? 0),
    lowerCase: String(policy.lowerCase ?? 0),
    upperCase: String(policy.upperCase ?? 0),
    digits: String(policy.digits ?? 0),
    specialChar: String(policy.specialChar ?? 0),
    attempts: String(policy.attempts ?? 0),
    duration: String(policy.duration ?? 0),
    expiration: String(policy.expiration ?? 0),
    history: String(policy.history ?? 0),
    occurances: String(policy.occurances ?? 0),
    username: (policy.username ?? 0) > 0,
    alphabetical: (policy.alphabetical ?? 0) > 0,
    numerical: (policy.numerical ?? 0) > 0,
    qwerty: (policy.qwerty ?? 0) > 0,
    dictionary: (policy.dictionary ?? 0) > 0
  };
}

function toNumber(value: string): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) && parsed >= 0 ? Math.round(parsed) : 0;
}

export function buildPasswordPolicyRequest(
  form: PasswordPolicyForm,
  t: (key: string) => string
): PasswordPolicy {
  const minLength = toNumber(form.minLength);
  const maxLength = toNumber(form.maxLength);
  if (minLength < 1) {
    throw new Error(t('passwordPolicy.form.minLengthRequired'));
  }
  if (maxLength > 0 && maxLength < minLength) {
    throw new Error(t('passwordPolicy.form.maxLengthInvalid'));
  }

  return {
    minLength,
    maxLength,
    lowerCase: toNumber(form.lowerCase),
    upperCase: toNumber(form.upperCase),
    digits: toNumber(form.digits),
    specialChar: toNumber(form.specialChar),
    attempts: toNumber(form.attempts),
    duration: toNumber(form.duration),
    expiration: toNumber(form.expiration),
    history: toNumber(form.history),
    occurances: toNumber(form.occurances),
    username: form.username ? 1 : 0,
    alphabetical: form.alphabetical ? 1 : 0,
    numerical: form.numerical ? 1 : 0,
    qwerty: form.qwerty ? 1 : 0,
    dictionary: form.dictionary ? 1 : 0
  };
}
