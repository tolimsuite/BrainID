import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import { Typography } from 'antd';
import type { ReactElement } from 'react';

const { Paragraph } = Typography;

export const CallbackUrl = (): ReactElement => {
  const t = useTranslation();
  return (
    <ProFormText
      label={t('pages.authn.identity_provider.config.callback_url')}
      name="redirectUri"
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
  );
};

export default CallbackUrl;
