import type { CurrentUserResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { List, Skeleton } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { ModifyEmail } from './modify-email';
import { ModifyPassword } from './modify-password';
import { ModifyPhone } from './modify-phone';
import { SessionManagement } from './sessions';

export interface SecurityViewProps {
  user?: CurrentUserResult;
  onRefresh: () => Promise<unknown>;
}

export const SecurityView = ({ user, onRefresh }: SecurityViewProps): ReactElement => {
  const t = useTranslation();
  const [passwordVisible, setPasswordVisible] = useState(false);
  const [phoneVisible, setPhoneVisible] = useState(false);
  const [emailVisible, setEmailVisible] = useState(false);

  if (!user) {
    return <Skeleton active paragraph={{ rows: 8 }} />;
  }

  const data = [
    {
      title: t('page.account.security.password'),
      description: undefined,
      action: () => setPasswordVisible(true)
    },
    {
      title: t('page.account.security.phone'),
      description: user.phone
        ? t('page.account.security.phone.bound', { phone: user.phone })
        : t('page.account.security.phone.unbound'),
      action: () => setPhoneVisible(true)
    },
    {
      title: t('page.account.security.email'),
      description: user.email
        ? t('page.account.security.email.bound', { email: user.email })
        : t('page.account.security.email.unbound'),
      action: () => setEmailVisible(true)
    }
  ];

  return (
    <>
      <Reveal>
        <List
          itemLayout="horizontal"
          dataSource={data}
          renderItem={(item) => (
            <List.Item
              actions={[
                <a
                  key="modify"
                  href="#"
                  onClick={(event) => {
                    event.preventDefault();
                    item.action();
                  }}
                >
                  {t('page.account.common.modify')}
                </a>
              ]}
            >
              <List.Item.Meta title={item.title} description={item.description} />
            </List.Item>
          )}
        />
      </Reveal>
      <SessionManagement />
      <ModifyPassword visible={passwordVisible} user={user} setVisible={setPasswordVisible} />
      <ModifyPhone visible={phoneVisible} setVisible={setPhoneVisible} onSaved={onRefresh} />
      <ModifyEmail visible={emailVisible} setVisible={setEmailVisible} onSaved={onRefresh} />
    </>
  );
};

export default SecurityView;
