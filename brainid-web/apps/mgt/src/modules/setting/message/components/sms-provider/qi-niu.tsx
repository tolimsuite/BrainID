import { EyeInvisibleOutlined, EyeTwoTone } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export const QiNiu = (): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name="accessKey"
        label="AccessKey"
        placeholder={t(
          'pages.setting.message.sms_provider.provider.qi_niu.access_key.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.qi_niu.access_key.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText.Password
        name="secretKey"
        label="SecretKey"
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.qi_niu.secret_key.rule.0.message'
            )
          }
        ]}
        placeholder={t(
          'pages.setting.message.sms_provider.provider.qi_niu.secret_key.placeholder'
        )}
        fieldProps={{
          autoComplete: 'new-password',
          iconRender: (value) => (value ? <EyeTwoTone /> : <EyeInvisibleOutlined />)
        }}
      />
    </>
  );
};

export default QiNiu;
