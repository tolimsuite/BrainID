import type { GenerateStyle, ProAliasToken } from '@ant-design/pro-components';
import { useStyle as useAntdStyle } from '@ant-design/pro-components';
import { ConfigProvider } from 'antd';
import { useContext } from 'react';

const { ConfigContext } = ConfigProvider;

interface UserSelectComponentToken extends ProAliasToken {
  antCls: string;
  prefixCls: string;
}

const genActionsStyle: GenerateStyle<UserSelectComponentToken> = (token) => {
  const { prefixCls, antCls } = token;

  return {
    [`${prefixCls}-popup`]: {
      [`span${antCls}-select-item-option-state`]: {
        display: 'contents !important'
      }
    }
  };
};

export default function useStyle(prefixCls?: string) {
  const { getPrefixCls } = useContext(ConfigContext || ConfigProvider.ConfigContext);
  const antCls = `.${getPrefixCls()}`;

  return useAntdStyle('UserSelectComponent', (token) => {
    const userSelectComponentToken: UserSelectComponentToken = {
      ...token,
      prefixCls: `.${prefixCls}`,
      antCls
    };

    return [genActionsStyle(userSelectComponentToken)];
  });
}
