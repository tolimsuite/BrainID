import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { Tabs } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import FineGrainedPolicyList from './components/fine-grained-policy-list';
import GlobalPolicyForm from './components/global-policy-form';

type PasswordPolicyTab = 'global' | 'fine-grained';

export const PasswordPolicy = (): ReactElement => {
  const t = useTranslation();
  const [activeTab, setActiveTab] = useState<PasswordPolicyTab>('global');

  return (
    <PageContainer content={t('pages.setting.security.desc')}>
      <Tabs
        activeKey={activeTab}
        onChange={(key) => setActiveTab(key as PasswordPolicyTab)}
        items={[
          {
            key: 'global',
            label: t('pages.setting.security.password_policy.tabs.global'),
            children: <GlobalPolicyForm />
          },
          {
            key: 'fine-grained',
            label: t('pages.setting.security.password_policy.tabs.fine_grained'),
            children: <FineGrainedPolicyList />
          }
        ]}
      />
    </PageContainer>
  );
};

export default PasswordPolicy;
