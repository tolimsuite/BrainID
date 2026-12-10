import { EyeInvisibleOutlined, EyeTwoTone } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormSelect, ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

import { Region } from '../../constant';

export const Tencent = (): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormSelect
        name="region"
        label={t('pages.setting.message.sms_provider.provider.tencent.region')}
        placeholder={t(
          'pages.setting.message.sms_provider.provider.tencent.region.placeholder'
        )}
        initialValue={Region.GUANGZHOU}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.tencent.region.rule.0.message'
            )
          }
        ]}
        options={[
          {
            label: t('pages.setting.message.sms_provider.provider.tencent.region.beijing'),
            value: Region.BEIJING
          },
          {
            label: t('pages.setting.message.sms_provider.provider.tencent.region.guangzhou'),
            value: Region.GUANGZHOU
          },
          {
            label: t('pages.setting.message.sms_provider.provider.tencent.region.nanjing'),
            value: Region.NANJING
          }
        ]}
      />
      <ProFormText
        name="secretId"
        label="SecretId"
        placeholder={t(
          'pages.setting.message.sms_provider.provider.tencent.secret_id.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.tencent.secret_id.rule.0.message'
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
              'pages.setting.message.sms_provider.provider.tencent.secret_key.rule.0.message'
            )
          }
        ]}
        placeholder={t(
          'pages.setting.message.sms_provider.provider.tencent.secret_key.placeholder'
        )}
        fieldProps={{
          iconRender: (value) => (value ? <EyeTwoTone /> : <EyeInvisibleOutlined />)
        }}
      />
      <ProFormText
        name="sdkAppId"
        label={t('pages.setting.message.sms_provider.provider.tencent.sdk_app_id')}
        placeholder={t(
          'pages.setting.message.sms_provider.provider.tencent.sdk_app_id.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.tencent.sdk_app_id.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name="signName"
        label={t('pages.setting.message.sms_provider.provider.tencent.sign_name')}
        placeholder={t(
          'pages.setting.message.sms_provider.provider.tencent.sign_name.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.message.sms_provider.provider.tencent.sign_name.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
    </>
  );
};

export default Tencent;
