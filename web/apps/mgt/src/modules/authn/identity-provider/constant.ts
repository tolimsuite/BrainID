export enum IdentityProviderCategory {
  social = 'social',
  enterprise = 'enterprise'
}

export enum IdentityProviderType {
  feishu_oauth = 'feishu_oauth',
  dingtalk_oauth = 'dingtalk_oauth'
}

export const EXIST_CALLBACK = [
  IdentityProviderType.dingtalk_oauth,
  IdentityProviderType.feishu_oauth
];

export const DRAWER_FORM_ITEM_LAYOUT = {
  labelCol: {
    span: 5
  },
  wrapperCol: {
    span: 19
  }
};
