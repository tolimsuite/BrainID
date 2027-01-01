import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export const MaxMind = (): ReactElement => {
  const t = useTranslation();
  return (
    <ProFormText.Password
      name={['config', 'sessionKey']}
      label={t('pages.setting.geoip.maxmind.form_text.label')}
      placeholder={t('common.secret.stored_placeholder')}
      fieldProps={{ autoComplete: 'new-password' }}
    />
  );
};

export default MaxMind;
