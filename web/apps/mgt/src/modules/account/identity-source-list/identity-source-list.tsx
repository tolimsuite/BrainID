import { history } from '@@/core/history';
import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ICON_LIST, PageContainer } from '@brainid/site-ui';
import type { IdentitySourceListResult } from '@brainid/api-client';
import { ProList } from '@ant-design/pro-components';
import type { ActionType } from '@ant-design/pro-components';
import { App, Avatar, Button, Tag } from 'antd';
import { Fragment, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import CreateModal from './components/create-modal';
import {
  createIdentitySource,
  deleteIdentitySource,
  disableIdentitySource,
  enableIdentitySource,
  getIdentityProviderList
} from './service';
import useStyle from './style';

const prefixCls = 'identity-source-list';

const onDetailClick = (id: string, provider: string): void => {
  history.push(`/account/identity-source/detail?id=${id}&type=config&provider=${provider}`);
};

export const IdentitySourceList = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:identity_source:manage');
  const [createModalVisible, setCreateModalVisible] = useState(false);
  const actionRef = useRef<ActionType>(undefined);
  const { styles } = useStyle();

  const ListContent = (data: IdentitySourceListResult): ReactElement => (
    <div className={`${prefixCls}-content`}>
      <div className={`${prefixCls}-item-content`}>
        {data.enabled ? (
          <Tag color="#5BD8A6">{t('app.enabled')}</Tag>
        ) : (
          <Tag color="#e54545">{t('app.not_enabled')}</Tag>
        )}
      </div>
    </div>
  );

  return (
    <div className={styles.main}>
      <PageContainer
        content={t('pages.account.identity_source_list.desc')}
        className={prefixCls}
      >
        <ProList<IdentitySourceListResult>
          toolBarRender={() =>
            canManage
              ? [
                  <Button
                    key="add"
                    type="primary"
                    onClick={() => {
                      setCreateModalVisible(true);
                    }}
                  >
                    <PlusOutlined />
                    {t('pages.account.identity_source_list.tool_bar_render.button.add')}
                  </Button>
                ]
              : []
          }
          search={{}}
          rowKey="id"
          headerTitle={t('pages.account.identity_source_list')}
          actionRef={actionRef}
          split
          pagination={{ showQuickJumper: false, defaultPageSize: 5, size: 'small' }}
          showActions="always"
          request={async (params) => {
            const { list, total } = await getIdentityProviderList({
              current: params.current,
              pageSize: params.pageSize,
              name: params.name
            });
            return { data: list, success: true, total };
          }}
          form={{
            syncToUrl: (values, type) => {
              if (type === 'get') {
                return { ...values };
              }
              return values;
            }
          }}
          metas={{
            title: {
              title: t('pages.account.identity_source_list.metas.title'),
              dataIndex: 'name',
              render: (_, row) => (
                <span
                  onClick={() => {
                    onDetailClick(row.id ?? '', row.provider ?? '');
                  }}
                >
                  {row.name}
                </span>
              )
            },
            avatar: {
              search: false,
              render: (_, row) => (
                <Avatar
                  key={row.id}
                  shape="square"
                  size={50}
                  src={row.provider ? ICON_LIST[row.provider] : undefined}
                />
              )
            },
            description: {
              search: false,
              render: (_, row) => (row.remark ? <span>{row.remark}</span> : <span>{row.desc}</span>)
            },
            content: {
              search: false,
              render: (_, row) => [<ListContent key="context" {...row} />]
            },
            actions: {
              render: (_, row) => [
                ...(canManage
                  ? [
                <Fragment key="status">
                  {row.enabled ? (
                    <a
                      key="disabled"
                      onClick={() => {
                        const confirmed = modal.warning({
                          title: t(
                            'pages.account.identity_source_list.metas.actions.disable_title'
                          ),
                          content: t(
                            'pages.account.identity_source_list.metas.actions.disable_content'
                          ),
                          okText: t('app.confirm'),
                          centered: true,
                          okType: 'primary',
                          okCancel: true,
                          cancelText: t('app.cancel'),
                          onOk: async () => {
                            const { success } = await disableIdentitySource(row.id ?? '');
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
                          title: t(
                            'pages.account.identity_source_list.metas.actions.enable_title'
                          ),
                          content: t(
                            'pages.account.identity_source_list.metas.actions.enable_content'
                          ),
                          okText: t('app.confirm'),
                          centered: true,
                          okType: 'primary',
                          okCancel: true,
                          cancelText: t('app.cancel'),
                          onOk: async () => {
                            const { success } = await enableIdentitySource(row.id ?? '');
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
                  key="remove"
                  style={{ color: 'red' }}
                  onClick={() => {
                    const confirmed = modal.error({
                      title: t('pages.account.identity_source_list.metas.actions.delete_title'),
                      content: t(
                        'pages.account.identity_source_list.metas.actions.delete_content'
                      ),
                      okText: t('app.confirm'),
                      centered: true,
                      okType: 'primary',
                      okCancel: true,
                      cancelText: t('app.cancel'),
                      onOk: async () => {
                        const { success } = await deleteIdentitySource(row.id ?? '');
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
                  ]
                  : []),
                <a
                  key="detail"
                  onClick={() => {
                    onDetailClick(row.id ?? '', row.provider ?? '');
                  }}
                 href="#" onClickCapture={(event) => event.preventDefault()}>
                  {t('app.detail')}
                </a>
              ]
            }
          }}
        />
        <CreateModal
          visible={createModalVisible}
          onClose={() => {
            setCreateModalVisible(false);
          }}
          onFinish={async (values) => {
            try {
              const { result, success } = await createIdentitySource({
                name: values.name,
                provider: values.provider as never,
                remark: values.remark
              });
              if (success) {
                setCreateModalVisible(false);
                actionRef.current?.reload();
                const successModal = modal.success({
                  title: t('pages.account.identity_source_list.create_modal.success.title'),
                  content: t('pages.account.identity_source_list.create_modal.success.content'),
                  okText: t('pages.account.identity_source_list.create_modal.success.ok_text'),
                  onOk: () => {
                    successModal.destroy();
                    history.push(`/account/identity-source/detail?id=${result?.id ?? ''}`);
                  }
                });
                return true;
              }
              return false;
            } catch {
              return false;
            }
          }}
        />
      </PageContainer>
    </div>
  );
};

export default IdentitySourceList;
