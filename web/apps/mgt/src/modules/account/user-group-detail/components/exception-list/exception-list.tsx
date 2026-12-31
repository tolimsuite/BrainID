import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserAvatar, UserSelect } from '@brainid/site-ui';
import type { UserGroupMemberListResult } from '@brainid/api-client';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Col, Modal, Row, Space, Typography } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { readApiErrorMessage } from '../../../user-group-rule';
import {
  addUserGroupExceptions,
  getUserGroupExceptionList,
  removeUserGroupExceptions
} from '../../../user-list/requests';
import { fetchExceptionUsersByIds, searchExceptionUsers } from './user-option-service';

type ExceptionType = 'include' | 'exclude';

interface AddExceptionModalProps {
  open: boolean;
  userGroupId: string;
  exceptionType: ExceptionType;
  onCancel: () => void;
  onSuccess: () => void;
}

function AddExceptionModal({
  open,
  userGroupId,
  exceptionType,
  onCancel,
  onSuccess
}: AddExceptionModalProps): ReactElement {
  const t = useTranslation();
  const { message } = App.useApp();
  const [userIds, setUserIds] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (open) {
      setUserIds([]);
    }
  }, [open]);

  const handleOk = async (): Promise<void> => {
    if (userIds.length === 0) {
      message.warning(t('pages.account.user_group_detail.exception.select_required'));
      return;
    }
    setLoading(true);
    try {
      const response = await addUserGroupExceptions(userGroupId, exceptionType, userIds);
      if (response.success) {
        message.success(t('app.operation_success'));
        onSuccess();
        onCancel();
      } else {
        message.error(response.message ?? t('app.operation_failed'));
      }
    } catch (reason) {
      message.error(readApiErrorMessage(reason) ?? t('app.operation_failed'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      open={open}
      title={t(`pages.account.user_group_detail.exception.add_title.${exceptionType}`)}
      onCancel={onCancel}
      onOk={() => void handleOk()}
      confirmLoading={loading}
      destroyOnHidden
      width={600}
    >
      <UserSelect
        mode="multiple"
        value={userIds}
        onChange={(next) => setUserIds(Array.isArray(next) ? next.map(String) : [])}
        searchUsers={searchExceptionUsers}
        fetchUsersByIds={fetchExceptionUsersByIds}
        placeholder={t('pages.account.user_group_detail.exception.select_placeholder')}
        style={{ width: '100%' }}
      />
    </Modal>
  );
}

interface ExceptionSectionProps {
  userGroupId: string;
  exceptionType: ExceptionType;
  canManage: boolean;
  onChanged?: () => void;
}

function ExceptionSection({
  userGroupId,
  exceptionType,
  canManage,
  onChanged
}: ExceptionSectionProps): ReactElement {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const actionRef = useRef<ActionType>(undefined);
  const [addVisible, setAddVisible] = useState(false);
  const titleKey =
    exceptionType === 'include'
      ? 'pages.account.user_group_detail.exception.include_title'
      : 'pages.account.user_group_detail.exception.exclude_title';
  const hintKey =
    exceptionType === 'include'
      ? 'pages.account.user_group_detail.exception.include_hint'
      : 'pages.account.user_group_detail.exception.exclude_hint';

  const columns: ProColumns<UserGroupMemberListResult>[] = [
    {
      title: t('pages.account.user_group_detail.exception.column.full_name'),
      dataIndex: 'fullName',
      ellipsis: true,
      render: (_, record) => (
        <Space>
          {record.avatar ? (
            <UserAvatar size="small" avatar={record.avatar} username={record.fullName ?? ''} />
          ) : (
            <UserAvatar size="small" username={record.fullName ?? ''} />
          )}
          {record.fullName}
        </Space>
      )
    },
    {
      title: t('pages.account.user_group_detail.exception.column.phone'),
      dataIndex: 'phone',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.account.user_group_detail.exception.column.email'),
      dataIndex: 'email',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.account.user_group_detail.exception.column.organization'),
      dataIndex: 'orgDisplayPath',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.account.user_group_detail.exception.column.option'),
      key: 'option',
      valueType: 'option',
      width: 80,
      render: (_, record) => {
        if (!canManage) {
          return '-';
        }
        return (
        <a
          key="remove"
          style={{ color: 'red' }}
          onClick={() => {
            modal.confirm({
              centered: true,
              title: t('pages.account.user_group_detail.exception.remove_confirm_title'),
              content: t('pages.account.user_group_detail.exception.remove_confirm_content'),
              okText: t('app.confirm'),
              cancelText: t('app.cancel'),
              onOk: async () => {
                try {
                  const { success } = await removeUserGroupExceptions(userGroupId, exceptionType, [
                    record.id ?? ''
                  ]);
                  if (success) {
                    message.success(t('app.operation_success'));
                    actionRef.current?.reload();
                    onChanged?.();
                  }
                } catch (reason) {
                  message.error(readApiErrorMessage(reason) ?? t('app.operation_failed'));
                }
              }
            });
          }}
          href="#"
          onClickCapture={(event) => event.preventDefault()}
        >
          {t('pages.account.user_group_detail.exception.remove')}
        </a>
        );
      }
    }
  ];

  return (
    <div>
      <Typography.Paragraph type="secondary">{t(hintKey)}</Typography.Paragraph>
      <ProTable<UserGroupMemberListResult>
        actionRef={actionRef}
        headerTitle={t(titleKey)}
        rowKey="id"
        columns={columns}
        search={{ labelWidth: 'auto' }}
        options={false}
        scroll={{ x: 520 }}
        request={async (params) => {
          const result = await getUserGroupExceptionList(userGroupId, {
            exceptionType,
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
                    onClick={() => setAddVisible(true)}
                  >
                    {t('pages.account.user_group_detail.exception.add')}
                  </Button>
                ]
              }
            : undefined
        }
      />
      {canManage && (
        <AddExceptionModal
          open={addVisible}
          userGroupId={userGroupId}
          exceptionType={exceptionType}
          onCancel={() => setAddVisible(false)}
          onSuccess={() => {
            actionRef.current?.reload();
            onChanged?.();
          }}
        />
      )}
    </div>
  );
}

export interface ExceptionListProps {
  userGroupId: string;
  canManage?: boolean;
  onChanged?: () => void;
}

export const ExceptionList = ({
  userGroupId,
  canManage = false,
  onChanged
}: ExceptionListProps): ReactElement => {
  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} xl={12}>
        <ExceptionSection
          userGroupId={userGroupId}
          exceptionType="include"
          canManage={canManage}
          onChanged={onChanged}
        />
      </Col>
      <Col xs={24} xl={12}>
        <ExceptionSection
          userGroupId={userGroupId}
          exceptionType="exclude"
          canManage={canManage}
          onChanged={onChanged}
        />
      </Col>
    </Row>
  );
};

export default ExceptionList;
