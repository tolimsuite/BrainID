import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { getPageQuery } from '@/utils';

import AuthenticationPolicyConfig from '@/modules/authn/authentication-policy/config';

import Basic from './components/basic';
import DefensePolicy from './components/defense-policy';
import { TabType } from './constant';

function getInitialTab(): string {
  const tab = getPageQuery().tab;
  return Object.values(TabType).includes(tab as TabType) ? tab : TabType.basic;
}

export const Setting = (): ReactElement => {
  const t = useTranslation();
  const [tabActiveKey, setTabActiveKey] = useState<string>(getInitialTab);

  return (
    <PageContainer
      content={t('pages.setting.security.desc')}
      tabActiveKey={tabActiveKey}
      onTabChange={(key) => {
        setTabActiveKey(key);
        window.history.replaceState(null, '', `?tab=${key}`);
      }}
      tabList={[
        { key: TabType.basic, tab: t('pages.setting.basic_setting') },
        { key: TabType.defense_policy, tab: t('pages.setting.security.defense_policy') },
        { key: TabType.authentication_policy, tab: t('pages.setting.security.authentication_policy') }
      ]}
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
