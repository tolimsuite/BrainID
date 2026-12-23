import { EyeInvisibleOutlined, EyeTwoTone } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export const MinIo = (): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name={['config', 'accessKey']}
        label="AccessKey"
        placeholder={t('pages.setting.storage_provider.provider.minio.access_key.placeholder')}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.minio.access_key.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText.Password
        name={['config', 'secretKey']}
        label="SecretKey"
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.minio.secret_key.rule.0.message'
            )
          }
        ]}
        placeholder={t('pages.setting.storage_provider.provider.minio.secret_key.placeholder')}
        fieldProps={{
          autoComplete: 'new-password',
          iconRender: (value) => (value ? <EyeTwoTone /> : <EyeInvisibleOutlined />)
        }}
      />
      <ProFormText
        name={['config', 'domain']}
        label={t('pages.setting.storage_provider.provider.minio.domain')}
        placeholder={t('pages.setting.storage_provider.provider.minio.domain.placeholder')}
        rules={[
          {
            required: true,
            message: t('pages.setting.storage_provider.provider.minio.domain.rule.0.message')
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'endpoint']}
        label={t('pages.setting.storage_provider.provider.minio.endpoint')}
        placeholder={t('pages.setting.storage_provider.provider.minio.endpoint.placeholder')}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.minio.endpoint.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'bucket']}
        label="Bucket"
        placeholder={t('pages.setting.storage_provider.provider.minio.bucket.placeholder')}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.minio.bucket.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
    </>
  );
};

export default MinIo;
