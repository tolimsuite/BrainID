export interface SecurityDefensePolicyConfig {
  loginFailureDuration?: number;
  loginFailureCount?: number;
  autoUnlockTime?: number;
  contentSecurityPolicy?: string;
}

export interface BasicSettingConfig {
  sessionMaximum?: number;
  sessionValidTime?: number;
  rememberMeValidTime?: number;
  verifyCodeValidTime?: number;
}
