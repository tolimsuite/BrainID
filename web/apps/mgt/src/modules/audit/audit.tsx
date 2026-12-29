import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { useState } from 'react';
import type { ReactElement } from 'react';

import Admin from './admin';
import { UserType } from './data';
import User from './user';

export const Audit = (): ReactElement => {
  const t = useTranslation();
  const [tabActiveKey, setTabActiveKey] = useState<string>(UserType.user);

  return (
    <PageContainer
      tabActiveKey={tabActiveKey}
      onTabChange={(key) => {
        setTabActiveKey(key);
      }}
      tabList={[
        { key: UserType.user, tab: t('pages.audit.user') },
        { key: UserType.admin, tab: t('pages.audit.admin') }
      ]}
      content={t('pages.audit.desc')}
    >
      <PageTransition transitionKey={tabActiveKey}>
        {tabActiveKey === UserType.user && <User />}
        {tabActiveKey === UserType.admin && <Admin />}
      </PageTransition>
    </PageContainer>
  );
};

export default Audit;
