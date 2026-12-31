import { PlusOutlined } from '@ant-design/icons';
import type { PositionMemberListResult, PositionResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserAvatar, UserSelect } from '@brainid/site-ui';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Drawer, Modal, Space, Typography } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { readApiErrorMessage } from '../error';
import {
  addPositionMembers,
  fetchPositionUsersByIds,
  getPositionMembers,
  removePositionMembers,
  searchPositionUsers
} from '../service';

export interface PositionMembersProps {
  open: boolean;
  position?: PositionResult;
  canManage?: boolean;
  onClose: () => void;
  onChanged?: () => void;
}

export const PositionMembers = ({
  open,
  position,
  canManage = false,
  onClose,
  onChanged
}: PositionMembersProps): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const actionRef = useRef<ActionType>(undefined);
  const [memberCount, setMemberCount] = useState(0);
  const [addOpen, setAddOpen] = useState(false);
  const [selectedUserIds, setSelectedUserIds] = useState<string[]>([]);
  const [adding, setAdding] = useState(false);

  useEffect(() => {
    if (open) {
      setMemberCount(position?.memberCount ?? 0);
    }
  }, [open, position]);

  const confirmRemove = (record: PositionMemberListResult): void => {
    if (!position?.id) {
      return;
    }
    modal.confirm({
      title: t('pages.account.position.members.remove_title'),
      content: t('pages.account.position.members.remove_confirm', {
        name: record.fullName ?? record.username ?? ''
      }),
      okText: t('app.confirm'),
      cancelText: t('app.cancel'),
      centered: true,
      onOk: async () => {
        try {
          const { success, message: apiMessage } = await removePositionMembers(position.id ?? '', [
            record.id ?? ''
          ]);
          if (!success) {
            message.error(
              apiMessage ?? t('pages.account.position.members.remove_failed')
            );
            return;
          }
          message.success(t('pages.account.position.members.remove_success'));
          actionRef.current?.reload();
          onChanged?.();
        } catch (reason) {
          message.error(
            readApiErrorMessage(reason) ?? t('pages.account.position.members.remove_failed')
          );
        }
      }
    });
  };

  const handleAdd = async (): Promise<void> => {
    if (!position?.id) {
      return;
    }
    if (selectedUserIds.length === 0) {
      message.warning(t('pages.account.position.members.selected_required'));
      return;
    }
    setAdding(true);
    try {
      const { success, message: apiMessage } = await addPositionMembers(
        position.id,
        selectedUserIds
      );
      if (!success) {
        message.error(apiMessage ?? t('pages.account.position.members.add_failed'));
        return;
      }
      message.success(t('pages.account.position.members.add_success'));
      setAddOpen(false);
      setSelectedUserIds([]);
      actionRef.current?.reload();
      onChanged?.();
    } catch (reason) {
      message.error(
        readApiErrorMessage(reason) ?? t('pages.account.position.members.add_failed')
      );
    } finally {
      setAdding(false);
    }
  };

  const columns: ProColumns<PositionMemberListResult>[] = [
    {
      title: t('pages.account.position.members.search.keyword'),
      dataIndex: 'keyword',
      hideInTable: true,
      fieldProps: {
        placeholder: t('pages.account.position.members.search.keyword.placeholder')
      }
    },
    {
      title: t('pages.account.position.members.columns.full_name'),
      dataIndex: 'fullName',
      ellipsis: true,
      fieldProps: {
        placeholder: t('pages.account.position.members.search.full_name.placeholder')
      },
      render: (_, record) => (
        <Space>
          <UserAvatar
            size="small"
            avatar={record.avatar}
            username={record.fullName ?? record.username ?? ''}
          />
          <span>{record.fullName ?? record.username ?? ''}</span>
        </Space>
      )
    },
    {
      title: t('pages.account.position.members.columns.username'),
      dataIndex: 'username',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.position.members.columns.email'),
      dataIndex: 'email',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.position.members.columns.phone'),
      dataIndex: 'phone',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.position.members.columns.org_display_path'),
      dataIndex: 'orgDisplayPath',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.position.members.columns.option'),
      valueType: 'option',
      key: 'option',
      width: 100,
      search: false,
      render: (_, record) =>
        canManage ? (
          <Button type="link" danger size="small" onClick={() => confirmRemove(record)}>
            {t('pages.account.position.members.remove')}
          </Button>
        ) : (
          '-'
        )
    }
  ];

  return (
    <>
      <Drawer
        title={t('pages.account.position.members.title', {
          name: position?.name ?? ''
        })}
        open={open}
        width={900}
        destroyOnHidden
        onClose={onClose}
        extra={
          <Typography.Text type="secondary">
            {t('pages.account.position.members.member_count', { count: memberCount })}
          </Typography.Text>
        }
      >
        <ProTable<PositionMemberListResult>
          actionRef={actionRef}
          rowKey="id"
          columns={columns}
          search={{ labelWidth: 'auto' }}
          options={false}
          scroll={{ x: 760 }}
          params={{ id: position?.id }}
          request={async (params) => {
            if (!position?.id) {
              return { data: [], success: true, total: 0 };
            }
            const result = await getPositionMembers(position.id, {
              current: params.current,
              pageSize: params.pageSize,
              fullName: params.fullName as string | undefined,
              keyword: params.keyword as string | undefined
            });
            setMemberCount(result.total);
            return {
              data: result.list,
              success: true,
              total: result.total
            };
          }}
          pagination={{
            defaultPageSize: 10,
            showSizeChanger: false
          }}
          toolbar={
            canManage
              ? {
                  actions: [
                    <Button
                      key="add"
                      type="primary"
                      icon={<PlusOutlined />}
                      onClick={() => {
                        setSelectedUserIds([]);
                        setAddOpen(true);
                      }}
                    >
                      {t('pages.account.position.members.add')}
                    </Button>
                  ]
                }
              : undefined
          }
        />
      </Drawer>
      {canManage && (
        <Modal
          title={t('pages.account.position.members.add_title')}
          open={addOpen}
          onCancel={() => {
            setAddOpen(false);
            setSelectedUserIds([]);
          }}
          onOk={() => void handleAdd()}
          confirmLoading={adding}
          destroyOnHidden
          width={600}
          okText={t('app.confirm')}
          cancelText={t('app.cancel')}
        >
          <UserSelect
            mode="multiple"
            value={selectedUserIds}
            onChange={(next) =>
              setSelectedUserIds(Array.isArray(next) ? next.map(String) : [])
            }
            searchUsers={searchPositionUsers}
            fetchUsersByIds={fetchPositionUsersByIds}
            placeholder={t('pages.account.position.members.select_users_placeholder')}
            style={{ width: '100%' }}
          />
        </Modal>
      )}
    </>
  );
};

export default PositionMembers;
