import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { ICON_LIST, PageContainer } from '@brainid/site-ui';
import { ProList } from '@ant-design/pro-components';
import type { ActionType } from '@ant-design/pro-components';
import { App, Avatar, Button, Tag, Typography } from 'antd';
import { Fragment, useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import CreateModal from './components/create-modal';
import type { IdentityProviderFormValues } from './components/create-modal/create-modal';
import UpdateModal from './components/update-modal';
import { EXIST_CALLBACK, IdentityProviderCategory } from './constant';
import type { IdpUpdateParam, IdentityProviderCreateParam } from '@brainid/api-client';

import type { ListIdentityProvider } from './data';
import {
  createIdentityProvider,
  disableIdentityProvider,
  enableIdentityProvider,
  getIdentityProvider,
  getIdpList,
  removeIdentityProvider,
  updateIdentityProvider
} from './service';
import useStyle from './style';
import { getPageQuery } from '@/utils';
import { omitUnchangedSecrets } from '@/utils/secret';

const prefixCls = 'identity_provider-list';

const { Paragraph } = Typography;

interface IdentityProviderListProps {
  category: IdentityProviderCategory;
}

const IdentityProviderList = ({ category }: IdentityProviderListProps): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('authn:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [id, setId] = useState<string>();
  const [createVisible, setCreateVisible] = useState(false);
  const [updateVisible, setUpdateVisible] = useState(false);

  const onCreateFinish = async (values: IdentityProviderFormValues): Promise<boolean> => {
    try {
      const { success, result } = await createIdentityProvider({
        category: values.category ?? category,
        type: values.type as string,
        name: values.name as string,
        remark: values.remark,
        displayed: values.displayed,
        config: values.config as unknown as IdentityProviderCreateParam['config']
      });
      if (result && success) {
        if (result.id && EXIST_CALLBACK.includes(result.type as never)) {
          const sourceResult = await getIdentityProvider(result.id);
          if (sourceResult.success && sourceResult.result) {
            const successModal = modal.success({
              title: t('app.add_success'),
              content: (
                <>
                  {t('pages.authn.identity_provider.add_success_content')}
                  <Paragraph copyable={{ text: sourceResult.result.redirectUri }}>
                    <span>{sourceResult.result.redirectUri}</span>
                  </Paragraph>
                </>
              ),
              okText: t('app.confirm'),
              onOk: () => {
                successModal.destroy();
              }
            });
          }
        } else {
          message.success(t('app.add_success'));
        }
        setCreateVisible(false);
        actionRef.current?.reload();
        return true;
      }
      return false;
    } catch {
      return false;
    }
  };

  const ListContent = (data: ListIdentityProvider): ReactElement => (
    <div style={{ flex: 1, display: 'flex', justifyContent: 'flex-end' }}>
      <div className={`${prefixCls}-content`}>
        <div className={`${prefixCls}-item-content`}>
          {data.enabled ? (
            <Tag color="#5BD8A6">{t('pages.authn.identity_provider.enabled')}</Tag>
          ) : (
            <Tag color="#e54545">{t('pages.authn.identity_provider.not_enabled')}</Tag>
          )}
        </div>
      </div>
    </div>
  );

  return (
    <div className={prefixCls}>
      <ProList<ListIdentityProvider>
        actionRef={actionRef}
        rowKey="id"
        split
        pagination={{ showQuickJumper: false, defaultPageSize: 5, size: 'small' }}
        showActions="always"
        headerTitle={t('pages.authn.identity_provider.header_title')}
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  key="create"
                  icon={<PlusOutlined />}
                  type="primary"
                  onClick={() => {
                    setCreateVisible(true);
                  }}
                >
                  {t('pages.authn.identity_provider.add_button')}
                </Button>
              ]
            : []
        }
        request={async (params) => {
          const { list, total } = await getIdpList({
            category,
            current: params.current,
            pageSize: params.pageSize,
            name: params.name
          });
          return { data: list, success: true, total };
        }}
        search={{}}
        metas={{
          title: {
            dataIndex: 'name',
            title: t('pages.authn.identity_provider.metas_title'),
            render: (_, row) => (
              <span
                onClick={
                  canManage
                    ? () => {
                        setUpdateVisible(true);
                        setId(row.id);
                      }
                    : undefined
                }
              >
                {row.name}
              </span>
            )
          },
          avatar: {
            search: false,
            render: (_, row) => (
              <Avatar key={row.id} shape="square" size={50} src={ICON_LIST[row.type]} />
            )
          },
          description: {
            search: false,
            render: (_, row) =>
              row.remark ? <span>{row.remark}</span> : <span>{row.desc}</span>
          },
          content: {
            search: false,
            render: (_, row) => <ListContent key="context" {...row} />
          },
          actions: {
            render: (_, row) => canManage ? [
              <Fragment key="status">
                {row.enabled ? (
                  <a
                    key="disabled"
                    onClick={() => {
                      const confirmed = modal.warning({
                        title: t('pages.authn.identity_provider.disable_confirm_title'),
                        content: t('pages.authn.identity_provider.disable_confirm_content'),
                        okText: t('app.confirm'),
                        centered: true,
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await disableIdentityProvider(row.id);
                          if (success) {
                            confirmed.destroy();
                            message.success(t('app.operation_success'));
                            actionRef.current?.reload();
                          }
                        }
                      });
                    }}
                   href="#" onClickCapture={(event) => event.preventDefault()}>
                    {t('app.disable')}
                  </a>
                ) : (
                  <a
                    key="enabled"
                    onClick={() => {
                      const confirmed = modal.warning({
                        title: t('pages.authn.identity_provider.enable_confirm_title'),
                        content: t('pages.authn.identity_provider.enable_confirm_content'),
                        okText: t('app.confirm'),
                        centered: true,
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await enableIdentityProvider(row.id);
                          if (success) {
                            confirmed.destroy();
                            message.success(t('app.operation_success'));
                            actionRef.current?.reload();
                          }
                        }
                      });
                    }}
                   href="#" onClickCapture={(event) => event.preventDefault()}>
                    {t('app.enable')}
                  </a>
                )}
              </Fragment>,
              <a
                key="update"
                onClick={() => {
                  setId(row.id);
                  setUpdateVisible(true);
                }}
               href="#" onClickCapture={(event) => event.preventDefault()}>
                {t('pages.authn.identity_provider.metas_config')}
              </a>,
              <a
                key="remove"
                style={{ color: 'red' }}
                onClick={() => {
                  const confirmed = modal.error({
                    title: t('pages.authn.identity_provider.delete_confirm_title'),
                    content: t('pages.authn.identity_provider.delete_confirm_content'),
                    okText: t('app.confirm'),
                    centered: true,
                    okType: 'primary',
                    okCancel: true,
                    cancelText: t('app.cancel'),
                    onOk: async () => {
                      const { success } = await removeIdentityProvider(row.id);
                      if (success) {
                        confirmed.destroy();
                        message.success(t('app.operation_success'));
                        actionRef.current?.reload();
                      }
                    }
                  });
                }}
               href="#" onClickCapture={(event) => event.preventDefault()}>
                {t('app.delete')}
              </a>
            ] : []
          }
        }}
      />
      <CreateModal
        category={category}
        visible={createVisible}
        onCancel={() => {
          setCreateVisible(false);
        }}
        onFinish={onCreateFinish}
      />
      {id && (
        <UpdateModal
          visible={updateVisible}
          id={id}
          onFinish={async (values) => {
            const { success } = await updateIdentityProvider({
              id: values.id as string,
              name: values.name as string,
              type: values.type as string,
              remark: values.remark,
              displayed: values.displayed,
              config: omitUnchangedSecrets(
                (values.config ?? {}) as Record<string, unknown>,
                ['appSecret']
              ) as unknown as IdpUpdateParam['config']
            });
            if (success) {
              void message.success(t('app.operation_success'));
              setUpdateVisible(false);
              actionRef.current?.reload();
            }
          }}
          onCancel={() => {
            setUpdateVisible(false);
          }}
          afterClose={() => {
            setId(undefined);
          }}
        />
      )}
    </div>
  );
};

export const IdentityProvider = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyle();
  const [tabActiveKey, setTabActiveKey] = useState<string>();

  useEffect(() => {
    const query = getPageQuery();
    const type = query.type;
    const validTabs: string[] = Object.values(IdentityProviderCategory);
    if (!type || !validTabs.includes(type)) {
      setTabActiveKey(IdentityProviderCategory.enterprise);
      window.history.replaceState(
        null,
        '',
        `?type=${IdentityProviderCategory.enterprise}`
      );
      return;
    }
    setTabActiveKey(type);

  }, []);

  return (
    <div className={styles.main}>
      <PageContainer
        content={t('pages.authn.identity_provider.desc')}
        tabActiveKey={tabActiveKey}
        onTabChange={(key: string) => {
          setTabActiveKey(key);
          window.history.replaceState(null, '', `?type=${key}`);
        }}
        tabProps={{ size: 'small' }}
        className={prefixCls}
        tabList={[
          {
            tab: t('pages.authn.identity_provider.enterprise'),
            key: IdentityProviderCategory.enterprise
          }
        ]}
      >
        <PageTransition transitionKey={tabActiveKey ?? 'loading'}>
          {IdentityProviderCategory.enterprise === tabActiveKey && (
            <IdentityProviderList category={IdentityProviderCategory.enterprise} />
          )}
        </PageTransition>
      </PageContainer>
    </div>
  );
};

export default IdentityProvider;
