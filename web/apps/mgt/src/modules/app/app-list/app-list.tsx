import { history } from '@@/core/history';
import { ExclamationCircleFilled, PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import {
  ProCard,
  ProFormSelect,
  ProFormText,
  ProList,
  QueryFilter
} from '@ant-design/pro-components';
import type { ActionType } from '@ant-design/pro-components';
import { App, Avatar, Button, Space, Tag } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { AppProtocolType } from './data';
import type { AppList as AppListItem } from './data';
import { disableApp, enableApp, getAppList, removeApp } from './service';
import useStyle from './style';

const prefixCls = 'app-list';

export const AppListPage = (): ReactElement => {
  const { styles } = useStyle();
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [searchParams, setSearchParams] = useState<Record<string, unknown>>();

  const ListContent = (data: AppListItem): ReactElement => (
    <div className={`${prefixCls}-content`}>
      <div className={`${prefixCls}-item-content`}>
        <Space size={0} key={data.id}>
          {data.enabled ? (
            <Tag color="#5BD8A6" key={data.id}>
              {t('app.enabled')}
            </Tag>
          ) : (
            <Tag color="#e54545" key={data.id}>
              {t('app.not_enabled')}
            </Tag>
          )}
        </Space>
      </div>
    </div>
  );

  return (
    <div className={styles.main}>
      <PageContainer className={prefixCls} content={<span>{t('pages.app.list.desc')}</span>}>
        <ProCard styles={{ body: { padding: 0 } }}>
          <QueryFilter
            layout="horizontal"
            onFinish={(values) => {
              setSearchParams({ ...values });
              actionRef.current?.reset?.();
              return Promise.resolve();
            }}
            onReset={() => {
              setSearchParams({});
              actionRef.current?.reset?.();
            }}
          >
            <ProFormText name="name" label={t('pages.app.list.metas.title')} />
            <ProFormSelect
              name="protocol"
              label={t('pages.app.list.metas.protocol')}
              options={[
                {
                  label: t('pages.app.list.metas.protocol.oidc'),
                  value: AppProtocolType.oidc
                },
                {
                  label: t('pages.app.list.metas.protocol.jwt'),
                  value: AppProtocolType.jwt
                },
                {
                  label: t('pages.app.list.metas.protocol.form'),
                  value: AppProtocolType.form
                },
                {
                  label: t('pages.app.list.metas.protocol.cas'),
                  value: AppProtocolType.cas
                },
                {
                  label: t('pages.app.list.metas.protocol.saml'),
                  value: AppProtocolType.saml
                }
              ]}
            />
          </QueryFilter>
        </ProCard>
        <br />
        <ProList<AppListItem>
          search={false}
          params={{ ...searchParams }}
          actionRef={actionRef}
          rowKey="id"
          split
          showActions="always"
          pagination={{ defaultPageSize: 20, size: 'small' }}
          request={async (params) => {
            const { list, total } = await getAppList({
              current: params.current,
              pageSize: params.pageSize,
              name: params.name as string | undefined,
              protocol: params.protocol as string | undefined
            });
            return { data: list, success: true, total };
          }}
          headerTitle={t('pages.app.list.title')}
          form={{
            syncToUrl: (values, type) => {
              if (type === 'get') {
                return { ...values };
              }
              return values;
            }
          }}
          toolBarRender={() =>
            canManage
              ? [
                  <Button
                    key="create"
                    type="primary"
                    onClick={() => {
                      history.push('/app/create');
                    }}
                  >
                    <PlusOutlined />
                    {t('pages.app.list.tool_bar_render.add_app')}
                  </Button>
                ]
              : []
          }
          metas={{
            title: {
              dataIndex: 'name',
              title: t('pages.app.list.metas.title'),
              render: (text, row) => (
                <span
                  onClick={() => {
                    history.push(`/app/list/detail?id=${row.id}`);
                  }}
                >
                  {text}
                </span>
              )
            },
            avatar: {
              search: false,
              render: (_, row) => (
                <Avatar key={row.id} shape="square" size={45} src={row.icon} />
              )
            },
            description: { search: false, dataIndex: 'remark' },
            content: {
              search: false,
              render: (_, row) => [<ListContent key="context" {...row} />]
            },
            actions: {
              render: (_, row) => [
                ...(canManage
                  ? [
                row.enabled ? (
                  <a
                    key="disabled"
                    onClick={() => {
                      const confirmed = modal.warning({
                        centered: true,
                        title: t('pages.app.list.actions.disable_app'),
                        content: t('pages.app.list.actions.disable_app.confirm_content'),
                        okText: t('app.confirm'),
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await disableApp(row.id);
                          if (success) {
                            message.success(t('app.operation_success'));
                            confirmed.destroy();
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
                        centered: true,
                        title: t('pages.app.list.actions.enable_app'),
                        content: t('pages.app.list.actions.enable_app.confirm_content'),
                        okText: t('app.confirm'),
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await enableApp(row.id);
                          if (success) {
                            message.success(t('app.operation_success'));
                            confirmed.destroy();
                            actionRef.current?.reload();
                          }
                        }
                      });
                    }}
                   href="#" onClickCapture={(event) => event.preventDefault()}>
                    {t('app.enable')}
                  </a>
                )
                  ]
                  : []),
                <a
                  key="config"
                  onClick={() => {
                    history.push(
                      `/app/list/detail?id=${row.id}&protocol=${row.protocol}&name=${row.name}`
                    );
                  }}
                 href="#" onClickCapture={(event) => event.preventDefault()}>
                  {t('app.manage')}
                </a>,
                ...(canManage
                  ? [
                      <a
                        key="remove"
                        style={{ color: 'red' }}
                        onClick={() => {
                          const confirmed = modal.error({
                            centered: true,
                            title: t('pages.app.list.actions.delete.confirm_title'),
                            icon: <ExclamationCircleFilled />,
                            content: t('pages.app.list.actions.delete.confirm_content'),
                            okText: t('app.confirm'),
                            okType: 'primary',
                            okCancel: true,
                            cancelText: t('app.cancel'),
                            onOk: async () => {
                              const { success } = await removeApp(row.id);
                              if (success) {
                                message.success(t('app.operation_success'));
                                confirmed.destroy();
                                actionRef.current?.reload();
                              }
                            }
                          });
                        }}
                        href="#"
                        onClickCapture={(event) => event.preventDefault()}
                      >
                        {t('app.delete')}
                      </a>
                    ]
                  : [])
              ]
            }
          }}
        />
      </PageContainer>
    </div>
  );
};

export default AppListPage;
