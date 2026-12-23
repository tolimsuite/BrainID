import { EyeInvisibleOutlined, EyeTwoTone } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export const AliCloud = (): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name="accessKeyId"
        label="AccessKey ID"
        placeholder={t(
          'pages.setting.message.sms_provider.provider.aliyun.access_key_id.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.aliyun.access_key_id.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText.Password
        name="accessKeySecret"
        label="AccessKey Secret"
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.aliyun.access_key_secret.rule.0.message'
            )
          }
        ]}
        placeholder={t(
          'pages.setting.message.sms_provider.provider.aliyun.access_key_secret.placeholder'
        )}
        fieldProps={{
          autoComplete: 'new-password',
          iconRender: (value) => (value ? <EyeTwoTone /> : <EyeInvisibleOutlined />)
        }}
      />
      <ProFormText
        name="signName"
        label={t('pages.setting.message.sms_provider.provider.aliyun.sign_name')}
        placeholder={t(
          'pages.setting.message.sms_provider.provider.aliyun.sign_name.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.aliyun.sign_name.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
    </>
  );
};

export default AliCloud;
