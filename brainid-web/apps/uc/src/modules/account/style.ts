import type { GenerateStyle, ProAliasToken } from '@ant-design/pro-components';
import { useStyle as useProStyle } from '@ant-design/pro-components';
import { ConfigProvider } from 'antd';
import { useContext } from 'react';

const { ConfigContext } = ConfigProvider;

interface AccountToken extends ProAliasToken {
  antCls: string;
  prefixCls: string;
}

const genAccountStyle: GenerateStyle<AccountToken> = (token) => {
  const { prefixCls, antCls } = token;

  return {
    [`${prefixCls}`]: {
      minHeight: '100vh',
      backgroundColor: token.colorBgBase,
      ['&-header']: {
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        height: '56px',
        paddingInline: '24px',
        backgroundColor: token.colorBgBase,
        borderBottom: `1px solid ${token.colorSplit}`
      },
      ['&-main']: {
        display: 'flex',
        width: '100%',
        height: '100%',
        paddingTop: '16px',
        paddingBottom: '16px',
        backgroundColor: token.colorBgBase
      },
      ['&-left']: {
        width: '224px',
        [`${antCls}-menu-light${antCls}-menu-root${antCls}-menu-inline`]: {
          borderInlineEnd: `1px solid ${token.colorSplit}`,
          height: '100%'
        },
        [`${antCls}-menu-light:not(${antCls}-menu-horizontal) ${antCls}-menu-item-selected`]: {
          backgroundColor: token.layout?.sider?.colorBgMenuItemSelected ?? token.colorPrimaryBg,
          color: token.layout?.sider?.colorTextMenuSelected ?? token.colorPrimary
        }
      },
      ['&-right']: {
        flex: 1,
        padding: '8px 40px',
        [`${antCls}-list ${antCls}-list-item`]: {
          paddingInlineStart: 0
        },
        ['&-title']: {
          marginBottom: '12px',
          color: token.colorTextHeading,
          fontWeight: 500,
          fontSize: '20px',
          lineHeight: '28px'
        }
      },
      ['&-body']: {
        maxWidth: '640px',
        marginInline: 'auto'
      }
    },
    [`@media screen and (max-width: ${token.screenMD}px)`]: {
      [`${prefixCls}`]: {
        ['&-main']: {
          flexDirection: 'column'
        },
        ['&-left']: {
          width: '100%',
          border: 'none'
        },
        ['&-right']: {
          padding: '40px'
        }
      }
    }
  };
};

export default function useStyle(prefixCls?: string) {
  const { getPrefixCls } = useContext(ConfigContext || ConfigProvider.ConfigContext);
  const antCls = `.${getPrefixCls()}`;

  return useProStyle('AccountPage', (token) => {
    const accountToken: AccountToken = {
      ...token,
      prefixCls: `.${prefixCls}`,
      antCls
    };

    return [genAccountStyle(accountToken)];
  });
}
