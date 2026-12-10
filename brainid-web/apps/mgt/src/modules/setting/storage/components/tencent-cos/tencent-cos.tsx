import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export const TencentCos = (): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name={['config', 'domain']}
        label={t('pages.setting.storage_provider.provider.tencent_cos.domain')}
        placeholder={t('pages.setting.storage_provider.provider.tencent_cos.domain.placeholder')}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.tencent_cos.domain.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'appId']}
        label="AppId"
        placeholder={t(
          'pages.setting.storage_provider.provider.tencent_cos.app_id.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.tencent_cos.app_id.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'secretId']}
        label="SecretId"
        placeholder={t(
          'pages.setting.storage_provider.provider.tencent_cos.secret_id.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.tencent_cos.secret_id.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'new-password' }}
      />
      <ProFormText.Password
        name={['config', 'secretKey']}
        label="SecretKey"
        placeholder={t(
          'pages.setting.storage_provider.provider.tencent_cos.secret_key.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.tencent_cos.secret_key.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'region']}
        label="Region"
        placeholder={t(
          'pages.setting.storage_provider.provider.tencent_cos.region.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.tencent_cos.region.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'bucket']}
        label="Bucket"
        placeholder={t(
          'pages.setting.storage_provider.provider.tencent_cos.bucket.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.tencent_cos.bucket.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
    </>
  );
};

export default TencentCos;
