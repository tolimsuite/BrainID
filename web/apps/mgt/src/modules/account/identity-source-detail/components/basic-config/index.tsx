import { useTranslation } from '@brainid/site-i18n/react';
import type { ProFormInstance } from '@ant-design/pro-components';
import { ProFormText } from '@ant-design/pro-components';
import { Typography } from 'antd';
import type { RefObject } from 'react';


import { BASIC_CONFIG_FROM_PARAM } from '../../constant';
import { IdentitySourceProvider } from '../../../identity-source-list/constant';
import DingTalkConfig from './dingtalk-config';
import FeiShuConfig from './feishu-config';
import type { ReactElement } from 'react';

const { Paragraph } = Typography;

export interface BasicConfigInstance {
  configValidator: () => Promise<boolean>;
}

export interface BasicConfigProps {
  provider?: string;
  configured: boolean;
  canManage?: boolean;
  formRef?: RefObject<ProFormInstance | undefined>;
  basicConfigRef: RefObject<BasicConfigInstance | undefined>;
  onConfigValidator: (config: Record<string, string>) => Promise<boolean>;
}

export const BasicConfig = ({
  provider,
  configured,
  canManage = false,
  basicConfigRef,
  onConfigValidator,
  formRef
}: BasicConfigProps): ReactElement => {
  const t = useTranslation();
  return (
    <>
      {provider === IdentitySourceProvider.dingtalk && (
        <DingTalkConfig
          configured={configured}
          canManage={canManage}
          basicConfigRef={basicConfigRef}
          onConfigValidator={onConfigValidator}
          formRef={formRef}
        />
      )}
      {provider === IdentitySourceProvider.feishu && (
        <FeiShuConfig
          configured={configured}
          canManage={canManage}
          basicConfigRef={basicConfigRef}
          onConfigValidator={onConfigValidator}
          formRef={formRef}
        />
      )}
      <ProFormText
        label={t('pages.account.identity_source_detail.common.callback_uri')}
        name={BASIC_CONFIG_FROM_PARAM.callbackUrl}
        proFieldProps={{
          render: (value: string) =>
            value ? (
              <Paragraph copyable={{ text: value }} style={{ marginBottom: '0' }}>
                <span>{value}</span>
              </Paragraph>
            ) : null
        }}
        readonly
        fieldProps={{ autoComplete: 'off' }}
      />
    </>
  );
};

export default BasicConfig;
