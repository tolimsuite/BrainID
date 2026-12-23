import type { ReactNode } from 'react';

import IconFont from './IconFont';

export const ICON_LIST = {
  password: <IconFont name="icon-password" />,
  dingtalk: <IconFont name="icon-dingtalk" />,
  feishu: <IconFont name="icon-feishu" />,
  dingtalk_oauth: <IconFont name="icon-dingtalk" />,
  feishu_oauth: <IconFont name="icon-feishu" />,
  app_jwt: <IconFont name="icon-jwt" />,
  oidc: <IconFont name="icon-openid" />,
  app_form: <IconFont name="icon-form" />
} as Record<string, ReactNode>;
