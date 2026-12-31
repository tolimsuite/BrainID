import { history } from '@@/core/history';
import { ExclamationCircleFilled } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { ProDescriptions } from '@ant-design/pro-components';
import type { ProDescriptionsColumn } from '@ant-design/pro-components';
import { App, Button, Skeleton } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import AccessPolicy from './components/access-policy';
import AppAccount from './components/app-account';
import AppConfig from './components/app-config';
import AppProtocol from './components/app-protocol';
import { ConfigTabs } from './constant';
import type { GetApp } from './data';
import { getApp } from './service';
import { AppProtocolType } from '../app-list/data';
import { removeApp } from '../app-list/service';
import { useAdministratorPermission } from '@/components/administrator-permission';
import { getPageQuery } from '@/utils';

function buildDetailSearch(type: string, id: string): string {
  const params = new URLSearchParams({ type, id });
  return `?${params.toString()}`;
}

export const AppDetail = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const [app, setApp] = useState<GetApp>();
  const [loading, setLoading] = useState(true);
  const [tabActiveKey, setTabActiveKey] = useState<string>(ConfigTabs.app_config);
  const [id, setId] = useState('');
  const [typeParam, setTypeParam] = useState<string>();

  const goAppList = (): void => {
    history.push('/app');
  };

  useEffect(() => {
    const query = getPageQuery();
    const appId = query.id ?? '';
    const type = query.type;
    if (!appId) {
      void message.error(t('pages.app.config.detail.error'));
      goAppList();
      return;
    }
    setId(appId);
    const validTabs: string[] = Object.values(ConfigTabs);
    if (!type || !validTabs.includes(type)) {
      setTabActiveKey(ConfigTabs.app_config);
      window.history.replaceState(null, '', buildDetailSearch(ConfigTabs.app_config, appId));
      setTypeParam(undefined);
      return;
    }
    setTabActiveKey(type);
    setTypeParam(type);

  }, []);

  useEffect(() => {
    if (!id) {
      return;
    }
    let active = true;
    setLoading(true);
    void getApp(id)
      .then((result) => {
        if (active && result) {
          setApp(result);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [id]);

  const descriptionColumns: ProDescriptionsColumn<GetApp>[] = [
    {
      key: 'type',
      dataIndex: 'type',
      title: t('pages.app.config.detail.config.type'),
      editable: false,
      valueEnum: {
        custom_made: { text: t('pages.app.config.detail.config.type.value_enum.custom_made') },
        standard: { text: t('pages.app.config.detail.config.type.value_enum.standard') },
        self_developed: {
          text: t('pages.app.config.detail.config.type.value_enum.self_developed')
        }
      }
    },
    {
      key: 'enabled',
      dataIndex: 'enabled',
      title: t('pages.app.config.detail.config.enabled'),
      editable: false,
      valueEnum: {
        true: { text: t('app.normal'), status: 'Success' },
        false: { text: t('app.disable'), status: 'Error' }
      }
    },
    {
      key: 'clientId',
      dataIndex: 'clientId',
      title: t('pages.app.config.detail.config.client_id'),
      ellipsis: true,
      valueType: 'text',
      editable: false,
      copyable: true
    },
    {
      key: 'clientSecret',
      dataIndex: 'clientSecret',
      title: t('pages.app.config.detail.config.client_secret'),
      valueType: 'password',
      editable: false,
      copyable: true
    },
    {
      key: 'code',
      dataIndex: 'code',
      title: t('pages.app.config.detail.config.code'),
      copyable: true,
      editable: false
    },
    {
      key: 'createTime',
      dataIndex: 'createTime',
      title: t('pages.app.config.detail.config.create_time'),
      valueType: 'dateTime',
      copyable: false,
      editable: false
    }
  ];

  const description = loading ? (
    <Skeleton active paragraph={{ rows: 1 }} />
  ) : (
    <ProDescriptions<GetApp>
      size="small"
      column={2}
      dataSource={app}
      columns={descriptionColumns}
    />
  );

  const renderContent = (): ReactElement | null => {
    const tab = tabActiveKey;
    if (!app) {
      return null;
    }
    if (tab === ConfigTabs.app_config) {
      return <AppConfig app={app} onUpdate={setApp} />;
    }
    if (tab === ConfigTabs.protocol_config) {
      return <AppProtocol app={app} />;
    }
    if (tab === ConfigTabs.app_account) {
      return <AppAccount app={app} />;
    }
    if (tab === ConfigTabs.access_policy) {
      return <AccessPolicy app={app} />;
    }
    return null;
  };

  return (
    <PageContainer
      title={
        loading ? <Skeleton.Input style={{ width: 50 }} active size="small" /> : app?.name
      }
      onBack={() => {
        goAppList();
      }}
      loading={loading}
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
                    title: t('pages.app.config.detail.extra.delete_confirm_title'),
                    icon: <ExclamationCircleFilled />,
                    content: t('pages.app.config.detail.extra.delete_confirm_content'),
                    okText: t('app.confirm'),
                    okType: 'primary',
                    okCancel: true,
                    cancelText: t('app.cancel'),
                    onOk: async () => {
                      const { success } = await removeApp(id);
                      if (success) {
                        message.success(t('app.operation_success'));
                        confirmed.destroy();
                        goAppList();
                      }
                    }
                  });
                }}
              >
                {t('pages.app.config.detail.extra.delete')}
              </Button>
            ]
          : []
      }
      tabActiveKey={tabActiveKey}
      onTabChange={(key) => {
        setTabActiveKey(key);
        setTypeParam(key);
        window.history.replaceState(null, '', buildDetailSearch(key, id));
      }}
      tabList={[
        {
          key: ConfigTabs.app_config,
          tab: t('pages.app.config.detail.config')
        },
        {
          key: ConfigTabs.protocol_config,
          tab: t('pages.app.config.detail.protocol_config')
        },
        ...(app &&
        app.protocol &&
        ![AppProtocolType.oidc, AppProtocolType.cas, AppProtocolType.saml].includes(
          app.protocol.toLowerCase() as AppProtocolType
        )
          ? [
              {
                key: ConfigTabs.app_account,
                tab: t('pages.app.config.detail.protocol_config.app_account')
              }
            ]
          : []),
        {
          key: ConfigTabs.access_policy,
          tab: t('pages.app.config.detail.protocol_config.access_policy')
        }
      ]}
      content={description}
    >
      <PageTransition transitionKey={tabActiveKey ?? typeParam ?? 'loading'}>
        {typeParam !== undefined || tabActiveKey ? renderContent() : null}
      </PageTransition>
    </PageContainer>
  );
};

export default AppDetail;
