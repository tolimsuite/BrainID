export enum RESULT_STATE {

  EX900005 = 'EX900005',

  EX000102 = 'EX000102',
  SUCCESS = '200'
}

export enum SESSION_STATUS {
  REQUIRE_USER_BIND = 'require_user_bind',
  REQUIRE_RESET_PASSWORD = 'require_reset_password',
  REQUIRE_MFA = 'require_mfa'
}

export const RESET_PASSWORD_PATH = '/reset-password';
