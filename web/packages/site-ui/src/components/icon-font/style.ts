import type { GenerateStyle, ProAliasToken } from '@ant-design/pro-components';
import { useStyle as useAntdStyle } from '@ant-design/pro-components';
import { ConfigProvider } from 'antd';
import { useContext } from 'react';

const { ConfigContext } = ConfigProvider;

interface IconFontComponentToken extends ProAliasToken {
  antCls: string;
  prefixCls: string;
}

const genActionsStyle: GenerateStyle<IconFontComponentToken> = (token) => {
  const { prefixCls } = token;

  return {
    [`${prefixCls}`]: {
      width: '1.5em',
      height: '1.5em',
      overflow: 'hidden',
      fontSize: '30px',
      verticalAlign: '-0.15em',
      fill: 'currentColor'
    }
  };
};

export default function useStyle(prefixCls?: string) {
  const { getPrefixCls } = useContext(ConfigContext || ConfigProvider.ConfigContext);
  const antCls = `.${getPrefixCls()}`;

  return useAntdStyle('IconFontComponent', (token) => {
    const iconFontComponentToken: IconFontComponentToken = {
      ...token,
      prefixCls: `.${prefixCls}`,
      antCls
    };

    return [genActionsStyle(iconFontComponentToken)];
  });
}
