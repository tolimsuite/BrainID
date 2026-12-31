import { PlusOutlined } from '@ant-design/icons';
import type { PositionResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space, Switch } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import PositionForm from './components/position-form';
import PositionMembers from './components/position-members';
import type { PositionEditing } from './data';
import { readApiErrorMessage } from './error';
import {
  deletePosition,
  disablePosition,
  enablePosition,
  getPositionList
} from './service';

export const PositionPage = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:position:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [editing, setEditing] = useState<PositionEditing>();
  const [membersPosition, setMembersPosition] = useState<PositionResult>();
  const [statusLoadingId, setStatusLoadingId] = useState<string>();

  const toggleEnabled = async (record: PositionResult, checked: boolean): Promise<void> => {
    if (!record.id) {
      return;
    }
    setStatusLoadingId(record.id);
    try {
      const response = checked ? await enablePosition(record.id) : await disablePosition(record.id);
      if (response.success) {
        message.success(t('pages.account.position.actions.status_success'));
        actionRef.current?.reload();
      } else {
        message.error(
          response.message ?? t('pages.account.position.actions.operation_failed')
        );
      }
    } catch (reason) {
      message.error(
        readApiErrorMessage(reason) ?? t('pages.account.position.actions.operation_failed')
      );
    } finally {
      setStatusLoadingId(undefined);
    }
  };

  const confirmDelete = (record: PositionResult): void => {
    if (!record.id) {
      return;
    }
    modal.confirm({
      title: t('pages.account.position.actions.delete_title'),
      content: t('pages.account.position.actions.delete_confirm', {
        name: record.name ?? ''
      }),
      okText: t('app.confirm'),
      cancelText: t('app.cancel'),
      centered: true,
      onOk: async () => {
        try {
          const response = await deletePosition(record.id ?? '');
          if (response.success) {
            message.success(t('pages.account.position.actions.delete_success'));
            actionRef.current?.reload();
          } else {
            message.error(
              response.message ?? t('pages.account.position.actions.operation_failed')
            );
          }
        } catch (reason) {
          message.error(
            readApiErrorMessage(reason) ?? t('pages.account.position.actions.operation_failed')
          );
        }
      }
    });
  };

  const columns: ProColumns<PositionResult>[] = [
    {
      title: t('pages.account.position.columns.name'),
      dataIndex: 'name',
      ellipsis: true,
      fixed: 'left',
      fieldProps: {
        placeholder: t('pages.account.position.search.name.placeholder')
      }
    },
    {
      title: t('pages.account.position.columns.code'),
      dataIndex: 'code',
      ellipsis: true,
      fieldProps: {
        placeholder: t('pages.account.position.search.code.placeholder')
      }
    },
    {
      title: t('pages.account.position.columns.sort'),
      dataIndex: 'sort',
      width: 90,
      align: 'center',
      search: false
    },
    {
      title: t('pages.account.position.columns.member_count'),
      dataIndex: 'memberCount',
      width: 100,
      align: 'center',
      search: false,
      render: (_, record) => record.memberCount ?? 0
    },
    {
      title: t('pages.account.position.columns.enabled'),
      dataIndex: 'enabled',
      width: 120,
      align: 'center',
      search: false,
      render: (_, record) => (
        <Switch
          checked={record.enabled !== false}
          checkedChildren={t('pages.account.position.columns.enabled.yes')}
          unCheckedChildren={t('pages.account.position.columns.enabled.no')}
          loading={statusLoadingId === record.id}
          disabled={!canManage}
          onChange={(checked) => void toggleEnabled(record, checked)}
        />
      )
    },
    {
      title: t('pages.account.position.columns.remark'),
      dataIndex: 'remark',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.position.columns.create_time'),
      dataIndex: 'createTime',
      valueType: 'dateTime',
      width: 180,
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.position.columns.option'),
      valueType: 'option',
      key: 'option',
      width: 260,
      fixed: 'right',
      search: false,
      render: (_, record) => (
        <Space size="small">
          <Button
            type="link"
            size="small"
            style={{ paddingInline: 0 }}
            onClick={() => setMembersPosition(record)}
          >
            {t('pages.account.position.actions.members')}
          </Button>
          {canManage && (
            <>
              <Button
                type="link"
                size="small"
                style={{ paddingInline: 0 }}
                onClick={() => setEditing(record)}
              >
                {t('pages.account.position.actions.edit')}
              </Button>
              <Button
                type="link"
                size="small"
                style={{ paddingInline: 0 }}
                loading={statusLoadingId === record.id}
                onClick={() => void toggleEnabled(record, record.enabled === false)}
              >
                {t(
                  record.enabled === false
                    ? 'pages.account.position.actions.enable'
                    : 'pages.account.position.actions.disable'
                )}
              </Button>
              <Button
                type="link"
                danger
                size="small"
                style={{ paddingInline: 0 }}
                onClick={() => confirmDelete(record)}
              >
                {t('pages.account.position.actions.delete')}
              </Button>
            </>
          )}
        </Space>
      )
    }
  ];

  const editingPosition = editing === 'create' ? undefined : editing;

  return (
    <PageContainer content={t('pages.account.position.desc')}>
      <ProTable<PositionResult>
        actionRef={actionRef}
        rowKey="id"
        columns={columns}
        search={{ labelWidth: 'auto' }}
        scroll={{ x: 1100 }}
        pagination={{
          size: 'small',
          defaultPageSize: 10,
          showSizeChanger: false
        }}
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  key="create"
                  type="primary"
                  icon={<PlusOutlined />}
                  onClick={() => setEditing('create')}
                >
                  {t('pages.account.position.create_button')}
                </Button>
              ]
            : []
        }
        request={async (params) => {
          const result = await getPositionList({
            current: params.current,
            pageSize: params.pageSize,
            name: params.name as string | undefined,
            code: params.code as string | undefined
          });
          return {
            data: result.list,
            success: true,
            total: result.total
          };
        }}
      />
      <PositionForm
        open={editing !== undefined}
        position={editingPosition}
        onCancel={() => setEditing(undefined)}
        onSaved={() => {
          setEditing(undefined);
          actionRef.current?.reload();
        }}
      />
      <PositionMembers
        open={membersPosition !== undefined}
        position={membersPosition}
        canManage={canManage}
        onClose={() => setMembersPosition(undefined)}
        onChanged={() => actionRef.current?.reload()}
      />
    </PageContainer>
  );
};

export default PositionPage;
