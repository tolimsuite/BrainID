import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export const S3 = (): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name={['config', 'endpoint']}
        label={t('pages.setting.storage_provider.provider.s3.endpoint')}
        placeholder={t('pages.setting.storage_provider.provider.s3.endpoint.placeholder')}
        rules={[
          {
            required: true,
            message: t('pages.setting.storage_provider.provider.s3.endpoint.rule.0.message')
          }
        ]}
      />
      <ProFormText
        name={['config', 'domain']}
        label={t('pages.setting.storage_provider.provider.s3.domain')}
        placeholder={t('pages.setting.storage_provider.provider.s3.domain.placeholder')}
        rules={[
          {
            required: true,
            message: t('pages.setting.storage_provider.provider.s3.domain.rule.0.message')
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'accessKeyId']}
        label="AccessKeyId"
        placeholder={t(
          'pages.setting.storage_provider.provider.s3.access_key_id.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.s3.access_key_id.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'new-password' }}
      />
      <ProFormText.Password
        name={['config', 'secretAccessKey']}
        label="SecretAccessKey"
        placeholder={t(
          'pages.setting.storage_provider.provider.s3.secret_access_key.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.s3.secret_access_key.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'bucket']}
        label="Bucket"
        placeholder={t('pages.setting.storage_provider.provider.s3.bucket.placeholder')}
        rules={[
          {
            required: true,
            message: t('pages.setting.storage_provider.provider.s3.bucket.rule.0.message')
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'region']}
        label="Region"
        placeholder={t('pages.setting.storage_provider.provider.s3.region.placeholder')}
        fieldProps={{ autoComplete: 'off' }}
      />
    </>
  );
};

export default S3;
