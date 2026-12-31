import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { useEffect, useMemo, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';
import { getPageQuery } from '@/utils';

import AuthenticationPolicyConfig from '@/modules/authn/authentication-policy/config';

import Basic from './components/basic';
import DefensePolicy from './components/defense-policy';
import { TabType } from './constant';

export const Setting = (): ReactElement => {
  const t = useTranslation();
  const { hasPermission } = useAdministratorPermission();
  const canViewSecurity = hasPermission('security:setting:view');
  const canViewAuthn = hasPermission('authn:view');
  const allowedTabs = useMemo(
    () => [
      ...(canViewSecurity
        ? [
            { key: TabType.basic, tab: t('pages.setting.basic_setting') },
            {
              key: TabType.defense_policy,
              tab: t('pages.setting.security.defense_policy')
            }
          ]
        : []),
      ...(canViewAuthn
        ? [
            {
              key: TabType.authentication_policy,
              tab: t('pages.setting.security.authentication_policy')
            }
          ]
        : [])
    ],
    [canViewAuthn, canViewSecurity, t]
  );
  const [tabActiveKey, setTabActiveKey] = useState<string>(() => {
    const requested = getPageQuery().tab;
    if (allowedTabs.some((tab) => tab.key === requested)) {
      return requested as string;
    }
    return allowedTabs[0]?.key ?? TabType.basic;
  });

  useEffect(() => {
    if (!allowedTabs.some((tab) => tab.key === tabActiveKey)) {
      setTabActiveKey(allowedTabs[0]?.key ?? TabType.basic);
    }
  }, [allowedTabs, tabActiveKey]);

  return (
    <PageContainer
      content={t('pages.setting.security.desc')}
      tabActiveKey={tabActiveKey}
      onTabChange={(key) => {
        setTabActiveKey(key);
        window.history.replaceState(null, '', `?tab=${key}`);
      }}
      tabList={allowedTabs}
    >
      <PageTransition transitionKey={tabActiveKey}>
        {tabActiveKey === TabType.basic && <Basic />}
        {tabActiveKey === TabType.defense_policy && <DefensePolicy />}
        {tabActiveKey === TabType.authentication_policy && <AuthenticationPolicyConfig />}
      </PageTransition>
    </PageContainer>
  );
};

export default Setting;
