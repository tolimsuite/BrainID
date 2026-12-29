import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { getPageQuery } from '@/utils';

import MailProvider from './components/mail-provider';
import MailTemplate from './components/mail-template';
import SmsProvider from './components/sms-provider';
import { TabType } from './constant';

function buildTabSearch(type: string): string {
  return `?${new URLSearchParams({ type }).toString()}`;
}

export const Message = (): ReactElement => {
  const t = useTranslation();
  const [activeKey, setActiveKey] = useState<string>();

  useEffect(() => {
    const query = getPageQuery();
    const type = query.type;
    if (!type || !Object.values(TabType).includes(type as TabType)) {
      setActiveKey(TabType.mail_template);
      window.history.replaceState(null, '', buildTabSearch(TabType.mail_template));
      return;
    }
    setActiveKey(type);

  }, []);

  return (
    <PageContainer
      content={t('pages.setting.message.desc')}
      tabActiveKey={activeKey}
      onTabChange={(key) => {
        setActiveKey(key);
        window.history.replaceState(null, '', buildTabSearch(key));
      }}
      tabList={[
        {
          tab: t('pages.setting.message.sms_template'),
          key: TabType.mail_template
        },
        {
          tab: t('pages.setting.message.mail'),
          key: TabType.mail
        },
        {
          tab: t('pages.setting.message.sms'),
          key: TabType.sms
        }
      ]}
    >
      <PageTransition transitionKey={activeKey ?? 'loading'}>
        {activeKey === TabType.mail && <MailProvider visible={activeKey === TabType.mail} />}
        {activeKey === TabType.mail_template && (
          <MailTemplate visible={activeKey === TabType.mail_template} />
        )}
        {activeKey === TabType.sms && <SmsProvider visible={activeKey === TabType.sms} />}
      </PageTransition>
    </PageContainer>
  );
};

export default Message;
