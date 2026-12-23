export interface WeakPasswordLib {
  value: string;
}

export interface PasswordPolicyConfig {
  passwordLeastLength?: number;
  passwordBiggestLength?: number;
  passwordComplexity?: string;
  passwordValidDays?: number;
  passwordValidWarnBeforeDays?: number;
  notSameChars?: number;
  includeAccountCheck?: boolean;
  historyPasswordCheck?: boolean;
  historyPasswordCheckCount?: number;
  illegalSequenceCheck?: boolean;
  weakPasswordCheck?: boolean;
  customWeakPassword?: string;
}
