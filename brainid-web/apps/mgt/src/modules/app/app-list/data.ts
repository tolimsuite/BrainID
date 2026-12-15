export interface AppList {
  id: string;
  name: string;
  icon?: string;
  protocol: string;
  enabled: boolean;
  type: string;
  template: string;
  remark?: string;
}

export enum AppProtocolType {
  oidc = 'oidc',
  jwt = 'jwt',
  form = 'form',
  cas = 'cas',
  saml = 'saml'
}
