import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserAvatar } from '@brainid/site-ui';
import type { UserGroupMemberListResult } from '@brainid/api-client';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { Alert, App, Button, Space, Table } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import AddMember from '../add-member';
import { addMemberToUserGroup, getUserGroupMemberList, removeUserGroupMember } from '../../../user-list/requests';

export interface MemberListProps {
  id: string;
  readOnly?: boolean;
  canManage?: boolean;
  refreshKey?: number;
}

export const MemberList = ({
  id,
  readOnly = false,
  canManage = false,
  refreshKey
}: MemberListProps): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const { message, modal } = App.useApp();
  const [addMemberVisible, setAddMemberVisible] = useState(false);

  const memberColumns: ProColumns<UserGroupMemberListResult>[] = [
    {
      title: t('pages.account.user_group_detail.add_member.columns.full_name'),
      dataIndex: 'fullName',
      fixed: 'left',
      ellipsis: true,
      width: 100,
      render: (_dom, record) => (
        <Space>
          {record.avatar ? (
            <UserAvatar size="small" avatar={record.avatar} username={record.fullName ?? ''} />
          ) : (
            <UserAvatar size="small" username={record.fullName ?? ''} />
          )}
          {record?.fullName}
        </Space>
      )
    },
    {
      title: t('pages.account.user_group_detail.common.phone'),
      align: 'center',
      width: 200,
      ellipsis: true,
      dataIndex: 'phone',
      search: false
    },
    {
      title: t('pages.account.user_group_detail.member_list.columns.email'),
      ellipsis: true,
      width: 200,
      dataIndex: 'email',
      search: false
    },
    {
      title: t('pages.account.user_group_detail.common.org_display_path'),
      dataIndex: 'orgDisplayPath',
      width: 300,
      search: false,
      ellipsis: true
    }
  ];

  const removeColumn: ProColumns<UserGroupMemberListResult> = {
    title: t('pages.account.user_group_detail.member_list.columns.option'),
    width: 75,
    align: 'center',
    key: 'option',
    fixed: 'right',
    valueType: 'option',
    render: (_, row) => [
      <a
        key="remove"
        style={{ color: 'red' }}
        onClick={() => {
          const confirmed = modal.error({
            title: t('pages.account.user_group_detail.member_list.columns.option.remove_title'),
            content: t(
              'pages.account.user_group_detail.member_list.columns.option.remove_content'
            ),
            okText: t('app.confirm'),
            centered: true,
            okType: 'primary',
            okCancel: true,
            cancelText: t('app.cancel'),
            onOk: async () => {
              const { success } = await removeUserGroupMember(id, [row.id ?? '']);
              if (success) {
                confirmed.destroy();
                message.success(t('app.operation_success'));
                actionRef.current?.reload();
              }
            }
          });
        }}
        href="#"
        onClickCapture={(event) => event.preventDefault()}
      >
        {t('pages.account.user_group_detail.member_list.columns.option.remove')}
      </a>
    ]
  };

  const canEdit = !readOnly && canManage;
  const columns = canEdit ? [...memberColumns, removeColumn] : memberColumns;

  return (
    <>
      {readOnly && (
        <Alert
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
          title={t('pages.account.user_group_detail.member_list.dynamic_hint')}
        />
      )}
      <ProTable<UserGroupMemberListResult>
        actionRef={actionRef}
        columns={columns}
        request={async (params) => {
          const result = await getUserGroupMemberList({
            id,
            current: params.current,
            pageSize: params.pageSize,
            fullName: params.fullName
          });
          return {
            data: result.list ?? [],
            success: true,
            total: result.pagination?.total ?? 0
          };
        }}
        params={{ id, refreshKey }}
        rowKey="id"
        scroll={{ x: 700 }}
        pagination={{
          defaultPageSize: 10,
          showQuickJumper: true
        }}
        dateFormatter="string"
        rowSelection={
          canEdit
            ? {
                selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
              }
            : undefined
        }
        tableAlertOptionRender={
          !canEdit
            ? undefined
            : ({ selectedRowKeys }) => (
                <Space size={16}>
                  <a
                    key="remove"
                    style={{ color: 'red' }}
                    onClick={() => {
                      const confirmed = modal.error({
                        title: t(
                          'pages.account.user_group_detail.member_list.columns.option.remove_title'
                        ),
                        content: t(
                          'pages.account.user_group_detail.member_list.columns.option.remove_content'
                        ),
                        okText: t('app.confirm'),
                        centered: true,
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await removeUserGroupMember(
                            id,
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
                    href="#"
                    onClickCapture={(event) => event.preventDefault()}
                  >
                    {t(
                      'pages.account.user_group_detail.member_list.table_alert_option_render.remove'
                    )}
                  </a>
                </Space>
              )
        }
        toolbar={
          canEdit
            ? {
                actions: [
                  <Button
                    key="add"
                    type="primary"
                    icon={<PlusOutlined />}
                    onClick={() => {
                      setAddMemberVisible(true);
                    }}
                  >
                    {t('pages.account.user_group_detail.member_list.toolbar.button')}
                  </Button>
                ]
              }
            : undefined
        }
      />
      {canEdit && (
        <AddMember
          groupId={id}
          onFinish={async (userIds) => {
            const { success } = await addMemberToUserGroup(id, userIds.map(String));
            if (success) {
              message.success(t('app.operation_success'));
              setAddMemberVisible(false);
              actionRef.current?.reload();
              return true;
            }
            return false;
          }}
          visible={addMemberVisible}
          onCancel={() => {
            setAddMemberVisible(false);
          }}
        />
      )}
    </>
  );
};

export default MemberList;
