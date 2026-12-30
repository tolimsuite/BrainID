export enum ConfigTabs {
  app_config = 'app_config',
  protocol_config = 'protocol_config',
  access_policy = 'access_policy',
  login_access = 'login_access',
  app_account = 'app_account'
}

export enum SsoScope {
  AUTHORIZATION = 'authorization',
  ALL_ACCESS = 'all_access',
  APPROVAL = 'approval'
}

export enum CertUsingType {
  JWT_ENCRYPT = 'jwt_encrypt'
}

export enum FormEncryptType {
  aes = 'aes',
  base64 = 'base64',
  md5 = 'md5'
}
