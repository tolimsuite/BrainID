import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { useState } from 'react';
import type { ReactElement } from 'react';

import Basic from './components/basic';
import DefensePolicy from './components/defense-policy';
import { TabType } from './constant';

export const Setting = (): ReactElement => {
  const t = useTranslation();
  const [tabActiveKey, setTabActiveKey] = useState<string>(TabType.basic);

  return (
    <PageContainer
      content={t('pages.setting.security.desc')}
      tabActiveKey={tabActiveKey}
      onTabChange={(key) => {
        setTabActiveKey(key);
      }}
      tabList={[
        { key: TabType.basic, tab: t('pages.setting.basic_setting') },
        { key: TabType.defense_policy, tab: t('pages.setting.security.defense_policy') }
      ]}
    >
      {tabActiveKey === TabType.basic && <Basic />}
      {tabActiveKey === TabType.defense_policy && <DefensePolicy />}
    </PageContainer>
  );
};

export default Setting;
