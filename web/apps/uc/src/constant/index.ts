export enum RESULT_STATE {
  // Digital signature verification failed
  EX900005 = 'EX900005',
  // Invalid verification code
  EX000102 = 'EX000102',
  SUCCESS = '200'
}

export enum SESSION_STATUS {
  REQUIRE_USER_BIND = 'require_user_bind',
  REQUIRE_RESET_PASSWORD = 'require_reset_password'
}

export enum ParamCheckType {
  EMAIL = 'EMAIL',
  PHONE = 'PHONE',
  NAME = 'NAME',
  CODE = 'CODE',
  USERNAME = 'USERNAME'
}

export enum FieldNames {
  PASSWORD = 'password',
  OTP = 'otp',
  PHONE = 'phone',
  EMAIL = 'email',
  NEW_PASSWORD = 'newPassword',
  VERIFY_CODE = 'verifyCode',
  CHANNEL = 'channel'
}
