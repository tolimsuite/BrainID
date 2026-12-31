import { history } from '@@/core/history';
import { ExclamationCircleFilled } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { App, Button } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import LoginAudit from './components/login-audit';
import UserInfo from './components/user-info';
import { UserDetailTabs } from './constant';
import { removeUser } from '../user-list/requests';
import { useAdministratorPermission } from '@/components/administrator-permission';
import { getPageQuery } from '@/utils';

function buildDetailSearch(type: string, id: string): string {
  const params = new URLSearchParams({ type, id });
  return `?${params.toString()}`;
}

export const UserDetail = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:user:manage');
  const [tabActiveKey, setTabActiveKey] = useState<string>();
  const [id, setId] = useState('');

  const goUserList = (): void => {
    history.push('/account/user');
  };

  useEffect(() => {
    const query = getPageQuery();
    const userId = query.id ?? '';
    const type = query.type;
    if (!userId) {
      void message.warning(t('pages.account.user_detail.user_info.not_selected'));
      goUserList();
      return;
    }
    setId(userId);
    if (!type || !(type in UserDetailTabs)) {
      setTabActiveKey(UserDetailTabs.user_info);
      window.history.replaceState(null, '', buildDetailSearch(UserDetailTabs.user_info, userId));
      return;
    }
    setTabActiveKey(type);

  }, []);

  return (
    <PageContainer
      title={t('menu.account.user.detail')}
      onBack={() => {
        goUserList();
      }}
      tabList={[
        {
          key: UserDetailTabs.user_info,
          tab: t('pages.account.user_detail.tabs.user_info')
        },
        {
          key: UserDetailTabs.login_audit,
          tab: t('pages.account.user_detail.tabs.login_audit')
        }
      ]}
      extra={
        canManage
          ? [
              <Button
                key="delete"
                type="primary"
                danger
                onClick={() => {
                  const confirmed = modal.error({
                    centered: true,
                    title: t('pages.account.user_detail.extra.delete.confirm_title'),
                    icon: <ExclamationCircleFilled />,
                    content: t('pages.account.user_detail.extra.delete.confirm_content'),
                    okText: t('app.confirm'),
                    okType: 'danger',
                    okCancel: true,
                    cancelText: t('app.cancel'),
                    onOk: async () => {
                      try {
                        const { success } = await removeUser(id);
                        if (success) {
                          message.success(t('app.operation_success'));
                          confirmed.destroy();
                          goUserList();
                        }
                      } catch {
                        message.error(t('app.operation_failed'));
                      }
                    }
                  });
                }}
              >
                {t('pages.account.user_detail.extra.delete')}
              </Button>
            ]
          : []
      }
      tabActiveKey={tabActiveKey}
      onTabChange={(key: string) => {
        setTabActiveKey(key);
        window.history.replaceState(null, '', buildDetailSearch(key, id));
      }}
    >
      <PageTransition transitionKey={tabActiveKey ?? 'loading'}>
        {UserDetailTabs.user_info === tabActiveKey && <UserInfo userId={id} />}
        {UserDetailTabs.login_audit === tabActiveKey && <LoginAudit userId={id} />}
      </PageTransition>
    </PageContainer>
  );
};

export default UserDetail;
