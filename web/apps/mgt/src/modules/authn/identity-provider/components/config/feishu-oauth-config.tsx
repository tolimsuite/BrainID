import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

import CallbackUrl from './callback-url';
import type { ProviderOAuthConfigProps } from './dingtalk-oauth-config';

export const FeiShuOAuthConfig = ({ isCreate }: ProviderOAuthConfigProps): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name={['config', 'appId']}
        label="AppId"
        rules={[{ required: true }]}
        extra={t('pages.authn.identity_provider.config.feishu_scan_code.app_id.extra')}
        fieldProps={{ autoComplete: 'off' }}
        placeholder={t('pages.authn.identity_provider.config.ding_talk_oauth.app_id.placeholder')}
      />
      <ProFormText.Password
        rules={isCreate ? [{ required: true }] : []}
        name={['config', 'appSecret']}
        label="AppSecret"
        extra={t('pages.authn.identity_provider.config.feishu_scan_code.app_id.extra')}
        placeholder={
          isCreate
            ? t('pages.authn.identity_provider.config.ding_talk_oauth.app_secret.placeholder')
            : t('common.secret.stored_placeholder')
        }
        fieldProps={{ autoComplete: 'off' }}
      />
      {!isCreate && <CallbackUrl />}
    </>
  );
};

export default FeiShuOAuthConfig;
