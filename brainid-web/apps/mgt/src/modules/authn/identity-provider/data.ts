export interface ListIdentityProvider {
  id: string;
  name: string;
  desc?: string;
  remark?: string;
  type: string;
  enabled: boolean;
  displayed: boolean;
}

export interface GetIdentityProvider {
  id: string;
  name: string;
  type: string;
  remark?: string;
  displayed: boolean;
  redirectUri?: string;
  config?: Record<string, unknown>;
}
