export interface GetApp {
  id: string;
  type?: string;
  name: string;
  icon?: string;
  template?: string;
  protocol: string;
  protocolName?: string;
  clientId?: string;
  clientSecret?: string;
  initLoginUrl?: string;
  nameIdValueType?: string;
  authorizationType?: string;
  requireAuthConsent?: boolean;
  enabled?: boolean;
  remark?: string;
  groupIds?: string[];
  openApiScopes?: string[];
  openApiOrganizationIds?: string[];
  logoutNotificationUrl?: string;
  code?: string;
  createTime?: string;
}
