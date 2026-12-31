import { history } from '@@/core/history';
import { PlusOutlined, QuestionCircleOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserAvatar } from '@brainid/site-ui';
import type { UserListResult } from '@brainid/api-client';
import { ProTable, TableDropdown } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import {
  App,
  Badge,
  Button,
  Card,
  Checkbox,
  Divider,
  Skeleton,
  Space,
  Table,
  Tooltip,
  Typography
} from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import CreateUser from '../create-user';
import MergeUser from '../merge-user';
import UpdateUser from '../update-user';
import {
  disableUser,
  enableUser,
  getUserList,
  mergeUser,
  removeBatchUser,
  removeUser,
  unlockUser
} from '../../requests';
import type { UserListQuery } from '../../requests';
import ResetPasswordModel from './reset-password-model';
import useStyle from './style';

const { Text, Link } = Typography;

export interface UserListProps {
  organization?: { id: string; name: string };
}

const LOCKED_STATUSES = ['locked', 'expired_locked', 'password_expired_locked'];

export const User = ({ organization }: UserListProps): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const { styles: className } = useStyle();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:user:manage');
  const canViewIdentitySources = hasPermission('account:identity_source:view');
  const [inclSubOrganization, setInclSubOrganization] = useState(true);
  const [id, setId] = useState<string>();
  const [createUserVisible, setCreateUserVisible] = useState(false);
  const [updateUserVisible, setUpdateUserVisible] = useState(false);
  const [resetPasswordVisible, setResetPasswordVisible] = useState(false);
  const [mergeVisible, setMergeVisible] = useState(false);
  const [mergeSource, setMergeSource] = useState<UserListResult>();

  const onDetailClick = (userId: string): void => {
    history.push(`/account/user/detail?id=${userId}&type=user_info`);
  };

  const columns: ProColumns<UserListResult>[] = [
    {
      title: t('pages.account.user_list.user.columns.username'),
      dataIndex: 'username',
      width: 130,
      ellipsis: true,
      renderText: (_dom, row) => (
        <Space>
          <UserAvatar avatar={row.avatar} username={row.username ?? ''} />
          <a
            onClick={() => {
              onDetailClick(row.id ?? '');
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {row.username}
          </a>
        </Space>
      )
    },
    {
      title: t('pages.account.user_list.user.columns.full_name'),
      align: 'left',
      dataIndex: 'fullName',
      ellipsis: true
    },
    {
      title: t('pages.account.user_list.user.columns.phone'),
      dataIndex: 'phone',
      align: 'left',
      ellipsis: true,
      renderText: (text, row) =>
        text ? (
          <span>
            {row.phoneVerified ? <Badge status="success" /> : <Badge status="error" />}
            &nbsp;
            {text}
          </span>
        ) : (
          text
        )
    },
    {
      title: t('pages.account.user_list.user.columns.email'),
      dataIndex: 'email',
      align: 'left',
      ellipsis: true,
      renderText: (text, row) =>
        text ? (
          <span>
            {row.emailVerified ? <Badge status="success" /> : <Badge status="error" />}
            &nbsp;
            {text}
          </span>
        ) : (
          text
        )
    },
    {
      title: t('pages.account.user_list.user.columns.data_origin'),
      dataIndex: 'dataOrigin',
      ellipsis: true,
      valueEnum: {
        input: {
          text: t('pages.account.user_list.user.columns.data_origin.value_enum.input')
        },
        dingtalk: {
          text: t('pages.account.user_list.user.columns.data_origin.value_enum.dingtalk')
        },
        feishu: {
          text: t('pages.account.user_list.user.columns.data_origin.value_enum.feishu')
        }
      }
    },
    {
      title: t('pages.account.user_list.user.columns.org_display_path'),
      dataIndex: 'orgDisplayPath',
      width: 300,
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_list.user.columns.status'),
      dataIndex: 'status',
      align: 'left',
      valueEnum: {
        enabled: { text: t('app.enable'), status: 'Success' },
        disabled: { text: t('app.disable'), status: 'Error' },
        locked: { text: t('app.lock'), status: 'Warning' },
        expired_locked: {
          text: t('pages.account.user_list.user.columns.status.value_enum.expired_locked'),
          status: 'Warning'
        },
        password_expired_locked: {
          text: t('pages.account.user_list.user.columns.status.value_enum.password_expired_locked'),
          status: 'Warning'
        }
      }
    },
    {
      title: t('pages.account.user_list.user.columns.last_auth_time'),
      dataIndex: 'lastAuthTime',
      search: false,
      ellipsis: true,
      align: 'center'
    },
    {
      title: t('pages.account.user_list.user.columns.option'),
      valueType: 'option',
      width: 130,
      align: 'center',
      fixed: 'right',
      render: (_text, row) => {
        if (!canManage) {
          return '-';
        }
        return (
        <Space>
          {row.status && LOCKED_STATUSES.includes(row.status) && (
            <a
              key="lock"
              onClick={() => {
                const confirmed = modal.warning({
                  title: t('pages.account.user_list.user.columns.option.unlock_title'),
                  content: t('pages.account.user_list.user.columns.option.unlock_content'),
                  okText: t('app.confirm'),
                  centered: true,
                  okType: 'primary',
                  okCancel: true,
                  cancelText: t('app.cancel'),
                  onOk: async () => {
                    const { success } = await unlockUser(row.id ?? '');
                    if (success) {
                      confirmed.destroy();
                      message.success(t('app.operation_success'));
                      actionRef.current?.reload();
                    }
                  }
                });
              }}
             href="#" onClickCapture={(event) => event.preventDefault()}>
              {t('pages.account.user_list.user.columns.option.unlock')}
            </a>
          )}
          {row.status === 'enabled' && (
            <a
              key="disabled"
              onClick={() => {
                const confirmed = modal.warning({
                  title: t('pages.account.user_list.user.columns.option.disable_title'),
                  content: t('pages.account.user_list.user.columns.option.disable_content'),
                  okText: t('app.confirm'),
                  centered: true,
                  okType: 'primary',
                  okCancel: true,
                  cancelText: t('app.cancel'),
                  onOk: async () => {
                    const { success } = await disableUser(row.id ?? '');
                    if (success) {
                      confirmed.destroy();
                      message.success(t('app.operation_success'));
                      actionRef.current?.reload();
                    }
                  }
                });
              }}
             href="#" onClickCapture={(event) => event.preventDefault()}>
              {t('pages.account.user_list.user.columns.option.disable')}
            </a>
          )}
          {row.status === 'disabled' && (
            <a
              key="enabled"
              onClick={() => {
                const confirmed = modal.warning({
                  title: t('pages.account.user_list.user.columns.option.enable_title'),
                  content: t('pages.account.user_list.user.columns.option.enable_content'),
                  okText: t('app.confirm'),
                  centered: true,
                  okType: 'primary',
                  okCancel: true,
                  cancelText: t('app.cancel'),
                  onOk: async () => {
                    const { success } = await enableUser(row.id ?? '');
                    if (success) {
                      confirmed.destroy();
                      message.success(t('app.operation_success'));
                      actionRef.current?.reload();
                    }
                  }
                });
              }}
             href="#" onClickCapture={(event) => event.preventDefault()}>
              {t('pages.account.user_list.user.columns.option.enable')}
            </a>
          )}
          <a
            key="update"
            onClick={() => {
              setId(row.id);
              setUpdateUserVisible(true);
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('app.update')}
          </a>
          <TableDropdown
            key="dropdown"
            onSelect={(key) => {
              if (key === 'reset-password') {
                setId(row.id);
                setResetPasswordVisible(true);
              }
              if (key === 'merge') {
                setMergeSource(row);
                setMergeVisible(true);
              }
            }}
            menus={[
              {
                key: 'delete',
                name: (
                  <span
                    style={{ color: 'red' }}
                    onClick={() => {
                      const confirmed = modal.error({
                        title: t('pages.account.user_list.user.columns.option.delete_title'),
                        content: t('pages.account.user_list.user.columns.option.delete_content'),
                        okText: t('app.confirm'),
                        centered: true,
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await removeUser(row.id ?? '');
                          if (success) {
                            confirmed.destroy();
                            message.success(t('app.operation_success'));
                            actionRef.current?.reload();
                          }
                        }
                      });
                    }}
                  >
                    {t('pages.account.user_list.user.columns.option.delete')}
                  </span>
                )
              },
              {
                key: 'reset-password',
                name: t('pages.account.user_list.user.columns.option.reset_password')
              },
              {
                key: 'merge',
                name: t('pages.account.user_list.user.columns.option.merge')
              }
            ]}
          />
        </Space>
        );
      }
    }
  ];

  return (
    <>
      {!organization ? (
        <Card style={{ height: 'calc(100vh - 200px)' }} variant="borderless">
          <Skeleton paragraph={{ rows: 10 }} active />
        </Card>
      ) : (
        <ProTable<UserListResult, UserListQuery>
          className={className}
          scroll={{ x: 'max-content' }}
          params={{ organizationId: organization.id, inclSubOrganization }}
          style={{ height: 'calc(100vh - 200px)', overflow: 'auto' }}
          cardProps={{ style: { minHeight: 'calc(100vh - 200px)' } }}
          search={{ defaultCollapsed: true }}
          rowSelection={
            canManage
              ? {
                  selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
                }
              : undefined
          }
          tableAlertRender={({ selectedRowKeys, onCleanSelected }) => (
            <Space size={24}>
              <span>
                {t('app.selected')} {selectedRowKeys.length} {t('app.item')}
                <a style={{ marginLeft: 8 }} onClick={onCleanSelected} href="#" onClickCapture={(event) => event.preventDefault()}>
                  {t('app.deselect')}
                </a>
              </span>
            </Space>
          )}
          tableAlertOptionRender={({ selectedRowKeys }) => {
            if (selectedRowKeys.length > 0) {
              return (
                <Space size={16}>
                  <a
                    style={{ color: 'red' }}
                    onClick={() => {
                      const confirmed = modal.error({
                        title: t('pages.account.user_list.user.batch_delete_title'),
                        content: t('pages.account.user_list.user.batch_delete_content'),
                        okText: t('app.confirm'),
                        centered: true,
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await removeBatchUser(
                            selectedRowKeys.map(String)
                          );
                          if (success) {
                            confirmed.destroy();
                            message.success(t('app.operation_success'));
                            actionRef.current?.reload();
                          }
                        }
                      });
                    }}
                   href="#" onClickCapture={(event) => event.preventDefault()}>
                    {t('app.batch_delete')}
                  </a>
                </Space>
              );
            }
            return <></>;
          }}
          columns={columns}
          actionRef={actionRef}
          pagination={{ defaultPageSize: 10, showQuickJumper: true }}
          request={async (params) => {
            const { list, pagination } = await getUserList(params);
            return {
              data: list ?? [],
              success: true,
              total: pagination?.total ?? 0
            };
          }}
          rowKey="id"
          dateFormatter="string"
          headerTitle={<Tooltip title={organization.name}>{organization.name}</Tooltip>}
          form={{
            syncToUrl: (values, type) => {
              if (type === 'get') {
                return { ...values };
              }
              return values;
            }
          }}
          toolBarRender={() => [
            <Space key="checkbox" style={{ alignItems: 'flex-start' }}>
              <Checkbox
                checked={inclSubOrganization}
                onChange={({ target: { checked } }) => {
                  setInclSubOrganization(checked);
                  actionRef.current?.reload();
                }}
              />
              <Tooltip title={t('pages.account.user_list.user.toolbar.tooltip.title')}>
                <Text ellipsis>
                  {t('pages.account.user_list.user.toolbar.tooltip.text')}
                  <QuestionCircleOutlined style={{ marginInlineStart: 3 }} />
                </Text>
              </Tooltip>
            </Space>,
            ...(canViewIdentitySources
              ? [
                  <Divider key="divider" type="vertical" />,
                  <Link
                    key="identity-import"
                    ellipsis
                    onClick={() => {
                      history.push('/account/identity-source');
                    }}
                  >
                    {t('pages.account.user_list.user.identity_import')}
                  </Link>
                ]
              : []),
            ...(canManage
              ? [
                  <Divider key="divider2" type="vertical" />,
                  <Button
                    type="primary"
                    key="create"
                    icon={<PlusOutlined />}
                    onClick={() => {
                      setCreateUserVisible(true);
                    }}
                  >
                    {t('pages.account.user_list.user.create')}
                  </Button>
                ]
              : [])
          ]}
        />
      )}
      {organization && (
        <CreateUser
          visible={createUserVisible}
          onCancel={() => {
            setCreateUserVisible(false);
          }}
          organization={{ id: organization.id, name: organization.name }}
          onFinish={async (success, continued) => {
            if (success) {
              actionRef.current?.reload();
              if (!continued) {
                setCreateUserVisible(false);
              }
            }
          }}
        />
      )}
      {id && (
        <UpdateUser
          id={id}
          visible={updateUserVisible}
          onCancel={() => {
            setUpdateUserVisible(false);
          }}
          onFinish={(success) => {
            if (success) {
              setUpdateUserVisible(false);
              actionRef.current?.reload();
            }
          }}
          afterClose={() => {
            setId(undefined);
          }}
        />
      )}
      {id && (
        <ResetPasswordModel
          id={id}
          visible={resetPasswordVisible}
          onCancel={() => {
            setResetPasswordVisible(false);
          }}
          afterClose={() => {
            setId(undefined);
          }}
        />
      )}
      <MergeUser
        open={mergeVisible}
        user={mergeSource}
        onCancel={() => {
          setMergeVisible(false);
        }}
        onFinish={async (targetUserId) => {
          const { success } = await mergeUser(mergeSource?.id ?? '', targetUserId);
          if (success) {
            message.success(t('app.operation_success'));
            setMergeVisible(false);
            actionRef.current?.reload();
          }
          return success;
        }}
      />
    </>
  );
};

export default User;
