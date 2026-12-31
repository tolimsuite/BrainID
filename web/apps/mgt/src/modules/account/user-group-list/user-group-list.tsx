import { history } from '@@/core/history';
import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import type { UserGroupListResult } from '@brainid/api-client';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space, Table, Tag } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import AddUserGroup from './components/add-user-group';
import type { UserGroupType } from './components/add-user-group/data';
import {
  REFRESH_POLL_INTERVAL_MS,
  RefreshStatusTag,
  isRefreshPending,
  readApiErrorMessage
} from '../user-group-rule';
import { createUserGroup, getUserGroupList, removeUserGroup } from '../user-list/requests';

const onDetailClick = (id: string): void => {
  history.push(`/account/user-group/detail?id=${id}&type=member`);
};

export const UserGroupList = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:user_group:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [addUserGroupVisible, setAddUserGroupVisible] = useState(false);
  const [addUserGroupType, setAddUserGroupType] = useState<UserGroupType>('static');
  const [loading, setLoading] = useState(false);
  const [hasPendingRefresh, setHasPendingRefresh] = useState(false);

  const openCreate = (groupType: UserGroupType): void => {
    setAddUserGroupType(groupType);
    setAddUserGroupVisible(true);
  };

  useEffect(() => {
    if (!hasPendingRefresh) {
      return;
    }
    const timer = window.setInterval(() => {
      void actionRef.current?.reload();
    }, REFRESH_POLL_INTERVAL_MS);
    return () => {
      window.clearInterval(timer);
    };
  }, [hasPendingRefresh]);

  const columns: ProColumns<UserGroupListResult>[] = [
    {
      title: t('pages.account.user_group_list.column.name'),
      dataIndex: 'name',
      ellipsis: true,
      fixed: 'left'
    },
    {
      title: t('pages.account.user_group_list.column.code'),
      dataIndex: 'code',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_group.group_type'),
      dataIndex: 'groupType',
      width: 100,
      valueEnum: {
        static: { text: t('pages.account.user_group.group_type.static') },
        dynamic: { text: t('pages.account.user_group.group_type.dynamic') }
      },
      render: (_, record) => (
        <Tag color={record.groupType === 'dynamic' ? 'blue' : 'default'}>
          {record.groupType === 'dynamic'
            ? t('pages.account.user_group.group_type.dynamic')
            : t('pages.account.user_group.group_type.static')}
        </Tag>
      )
    },
    {
      title: t('pages.account.user_group.member_count'),
      dataIndex: 'memberCount',
      width: 90,
      align: 'center',
      search: false,
      render: (_, record) => record.memberCount ?? 0
    },
    {
      title: t('pages.account.user_group.enabled'),
      dataIndex: 'enabled',
      width: 110,
      align: 'center',
      search: false,
      render: (_, record) => {
        const enabled = record.enabled !== false;
        return (
          <Tag color={enabled ? 'success' : 'default'}>
            {enabled
              ? t('pages.account.user_group.enabled.true')
              : t('pages.account.user_group.enabled.false')}
          </Tag>
        );
      }
    },
    {
      title: t('pages.account.user_group.refresh_status'),
      dataIndex: 'refreshStatus',
      width: 170,
      search: false,
      render: (_, record) => (
        <RefreshStatusTag
          status={record.refreshStatus}
          lastRefreshTime={record.lastRefreshTime}
          error={record.refreshError}
        />
      )
    },
    {
      title: t('pages.account.user_group_list.column.remark'),
      dataIndex: 'remark',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_group_list.column.create_time'),
      dataIndex: 'createTime',
      valueType: 'dateTime',
      align: 'center',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_group_list.column.option'),
      valueType: 'option',
      key: 'option',
      width: 120,
      align: 'center',
      fixed: 'right',
      render: (_text, record) => (
        <Space>
          <a
            key="detail"
            onClick={() => {
              onDetailClick(record.id ?? '');
            }}
            href="#"
            onClickCapture={(event) => event.preventDefault()}
          >
            {t('app.detail')}
          </a>
          {canManage && (
            <a
              key="remove"
              style={{ color: 'red' }}
              onClick={() => {
                modal.error({
                  title: t('pages.account.user_group_list.column.option.delete_title'),
                  content: t('pages.account.user_group_list.column.option.delete_content'),
                  okText: t('app.confirm'),
                  okType: 'primary',
                  cancelText: t('app.cancel'),
                  centered: true,
                  okCancel: true,
                  onOk: async () => {
                    setLoading(true);
                    try {
                      const { success } = await removeUserGroup(record.id ?? '');
                      if (success) {
                        message.success(t('app.operation_success'));
                        actionRef.current?.reload();
                      }
                    } catch {
                      message.error(t('app.operation_failed'));
                    } finally {
                      setLoading(false);
                    }
                  }
                });
              }}
              href="#"
              onClickCapture={(event) => event.preventDefault()}
            >
              {t('app.delete')}
            </a>
          )}
        </Space>
      )
    }
  ];

  return (
    <PageContainer content={t('pages.account.user_group_list.desc')}>
      <ProTable<UserGroupListResult>
        actionRef={actionRef}
        columns={columns}
        pagination={{
          size: 'small',
          defaultPageSize: 10,
          showSizeChanger: false
        }}
        rowKey="id"
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  key="create"
                  type="primary"
                  onClick={() => {
                    openCreate('static');
                  }}
                >
                  <PlusOutlined />
                  {t('pages.account.user_group_list.create_button')}
                </Button>,
                <Button
                  key="create-dynamic"
                  onClick={() => {
                    openCreate('dynamic');
                  }}
                >
                  {t('pages.account.user_group.create_dynamic_button')}
                </Button>
              ]
            : []
        }
        loading={loading}
        onLoadingChange={(nextLoading) => {
          if (typeof nextLoading === 'boolean') {
            setLoading(nextLoading);
          }
        }}
        form={{
          syncToUrl: (values, type) => {
            if (type === 'get') {
              return { ...values };
            }
            return values;
          }
        }}
        request={async (params) => {
          const result = await getUserGroupList({
            current: params.current,
            pageSize: params.pageSize,
            name: params.name,
            code: params.code,
            groupType: params.groupType as string | undefined
          });
          setHasPendingRefresh(
            (result.list ?? []).some((group) => isRefreshPending(group.refreshStatus))
          );
          return {
            data: result.list ?? [],
            success: true,
            total: result.pagination?.total ?? 0
          };
        }}
        rowSelection={{
          selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
        }}
      />
      <AddUserGroup
        visible={addUserGroupVisible}
        initialGroupType={addUserGroupType}
        onFinish={async (values) => {
          try {
            const result = await createUserGroup({
              name: values.name as string,
              code: values.code as string,
              remark: values.remark,
              groupType: values.groupType ?? 'static',
              filterRule:
                values.groupType === 'dynamic'
                  ? (values.filterRule as unknown as Record<string, unknown>)
                  : undefined
            });
            actionRef.current?.reload();
            if (result.success) {
              message.success(t('app.operation_success'));
              setAddUserGroupVisible(false);
              return true;
            }
            message.error(result.message ?? t('app.operation_failed'));
            return false;
          } catch (reason) {
            message.error(readApiErrorMessage(reason) ?? t('app.operation_failed'));
            return false;
          }
        }}
        onCancel={() => {
          setAddUserGroupVisible(false);
        }}
      />
    </PageContainer>
  );
};

export default UserGroupList;
