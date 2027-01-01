import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

import CallbackUrl from './callback-url';

export interface ProviderOAuthConfigProps {
  isCreate: boolean;
}

export const DingTalkOAuthConfig = ({ isCreate }: ProviderOAuthConfigProps): ReactElement => {
  const t = useTranslation();
  return (
    <>
      <ProFormText
        name={['config', 'appKey']}
        label="AppKey"
        rules={[{ required: true }]}
        extra={t('pages.authn.identity_provider.config.ding_talk_oauth.app_id.extra')}
        fieldProps={{ autoComplete: 'off' }}
        placeholder={t('pages.authn.identity_provider.config.ding_talk_oauth.app_id.placeholder')}
      />
      <ProFormText.Password
        rules={isCreate ? [{ required: true }] : []}
        name={['config', 'appSecret']}
        label="AppSecret"
        extra={t('pages.authn.identity_provider.config.ding_talk_oauth.app_id.extra')}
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

export default DingTalkOAuthConfig;
