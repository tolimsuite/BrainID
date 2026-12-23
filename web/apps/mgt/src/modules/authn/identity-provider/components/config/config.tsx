import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormSwitch } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

import { IdentityProviderType } from '../../constant';
import DingTalkOAuthConfig from './dingtalk-oauth-config';
import FeiShuOAuthConfig from './feishu-oauth-config';

export interface ConfigProps {
  type?: IdentityProviderType | string;
  isCreate?: boolean;
}

export const Config = ({ type, isCreate = false }: ConfigProps): ReactElement => {
  const t = useTranslation();
  return (
    <>
      {type === IdentityProviderType.dingtalk_oauth && (
        <DingTalkOAuthConfig isCreate={isCreate} />
      )}
      {type === IdentityProviderType.feishu_oauth && <FeiShuOAuthConfig isCreate={isCreate} />}
      <ProFormSwitch
        name={['displayed']}
        extra={t('pages.authn.identity_provider.config.form.switch.displayed.extra')}
        label={t('app.displayed')}
      />
    </>
  );
};

export default Config;
