import { EyeInvisibleOutlined, EyeTwoTone } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export const AliCloud = (): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name={['config', 'domain']}
        label={t('pages.setting.storage_provider.provider.aliyun_oss.domain')}
        placeholder={t('pages.setting.storage_provider.provider.aliyun_oss.domain.placeholder')}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.aliyun_oss.domain.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText
        name={['config', 'accessKeyId']}
        label="AccessKeyId"
        placeholder={t(
          'pages.setting.storage_provider.provider.aliyun_oss.access_key_id.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.aliyun_oss.access_key_id.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
      <ProFormText.Password
        name={['config', 'accessKeySecret']}
        label="AccessKeySecret"
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.aliyun_oss.access_key_secret.rule.0.message'
            )
          }
        ]}
        placeholder={t(
          'pages.setting.storage_provider.provider.aliyun_oss.access_key_secret.placeholder'
        )}
        fieldProps={{
          autoComplete: 'new-password',
          iconRender: (value) => (value ? <EyeTwoTone /> : <EyeInvisibleOutlined />)
        }}
      />
      <ProFormText
        name={['config', 'endpoint']}
        label={t('pages.setting.storage_provider.provider.aliyun_oss.endpoint')}
        placeholder={t(
          'pages.setting.storage_provider.provider.aliyun_oss.endpoint.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.aliyun_oss.endpoint.rule.0.message'
            )
          }
        ]}
      />
      <ProFormText
        name={['config', 'bucket']}
        label="Bucket"
        placeholder={t(
          'pages.setting.storage_provider.provider.aliyun_oss.bucket.placeholder'
        )}
        rules={[
          {
            required: true,
            message: t(
              'pages.setting.storage_provider.provider.aliyun_oss.bucket.rule.0.message'
            )
          }
        ]}
        fieldProps={{ autoComplete: 'off' }}
      />
    </>
  );
};

export default AliCloud;
