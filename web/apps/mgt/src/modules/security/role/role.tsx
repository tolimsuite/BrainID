import { PlusOutlined } from '@ant-design/icons';
import type { AdminRoleResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProCard, ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space, Tag } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import RoleForm from './components/role-form';
import { isSuperAdminRole } from './data';
import type { RoleListQuery } from './data';
import { deleteRole, disableRole, enableRole, getRoleList } from './service';
import useStyles from './style';

export const RolePage = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { styles, cx } = useStyles();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('security:administrator:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [editingRole, setEditingRole] = useState<AdminRoleResult | 'create'>();
  const [listRevision, setListRevision] = useState(0);

  const toggleRole = async (record: AdminRoleResult): Promise<void> => {
    const id = record.id;
    if (!id) {
      return;
    }
    const { success } = record.enabled ? await disableRole(id) : await enableRole(id);
    if (success) {
      message.success(t('pages.security.role.actions.status_success'));
      actionRef.current?.reload();
    } else {
      message.error(t('pages.security.role.actions.operation_failed'));
    }
  };

  const deleteRecord = (record: AdminRoleResult): void => {
    const id = record.id;
    if (!id) {
      return;
    }
    modal.error({
      title: t('pages.security.role.actions.delete_title'),
      content: t('pages.security.role.actions.delete_confirm', {
        name: record.name ?? ''
      }),
      okText: t('app.confirm'),
      okType: 'primary',
      cancelText: t('app.cancel'),
      centered: true,
      okCancel: true,
      onOk: async () => {
        const { success } = await deleteRole(id);
        if (success) {
          message.success(t('pages.security.role.actions.delete_success'));
          actionRef.current?.reload();
        } else {
          message.error(t('pages.security.role.actions.operation_failed'));
        }
      }
    });
  };

  const columns: ProColumns<AdminRoleResult>[] = [
    {
      title: t('pages.security.role.columns.name'),
      dataIndex: 'name',
      ellipsis: true,
      fieldProps: {
        placeholder: t('pages.security.role.search.name.placeholder')
      }
    },
    {
      title: t('pages.security.role.columns.code'),
      dataIndex: 'code',
      width: 160,
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.security.role.columns.description'),
      dataIndex: 'description',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.security.role.columns.permissions'),
      dataIndex: 'permissions',
      width: 140,
      search: false,
      render: (_, record) => {
        const permissions = record.permissions ?? [];
        if (permissions.includes('*')) {
          return t('pages.security.role.columns.permissions.all');
        }
        return t('pages.security.role.columns.permissions.count', {
          count: permissions.length
        });
      }
    },
    {
      title: t('pages.security.role.columns.builtin'),
      dataIndex: 'builtin',
      width: 100,
      search: false,
      render: (_, record) =>
        record.builtin ? <Tag>{t('pages.security.role.columns.builtin.yes')}</Tag> : '-'
    },
    {
      title: t('pages.security.role.columns.enabled'),
      dataIndex: 'enabled',
      width: 100,
      search: false,
      render: (_, record) =>
        record.enabled
          ? t('pages.security.role.columns.enabled.yes')
          : t('pages.security.role.columns.enabled.no')
    },
    {
      title: t('pages.security.role.columns.update_time'),
      dataIndex: 'updateTime',
      valueType: 'dateTime',
      width: 180,
      search: false
    },
    {
      title: t('pages.security.role.columns.actions'),
      valueType: 'option',
      key: 'option',
      width: 200,
      fixed: 'right',
      search: false,
      render: (_, record) => {
        const superAdmin = isSuperAdminRole(record);
        const canEdit = canManage && !superAdmin;
        const canToggle = canManage && !superAdmin;
        const canDelete = canManage && !superAdmin && !record.builtin;
        const disabledClass = styles.disabledAction;
        return (
          <Space>
            {canEdit ? (
              <a
                href="#"
                onClickCapture={(event) => event.preventDefault()}
                onClick={() => setEditingRole(record)}
              >
                {t('pages.security.role.actions.edit')}
              </a>
            ) : (
              <span className={disabledClass} aria-disabled="true">
                {t('pages.security.role.actions.edit')}
              </span>
            )}
            {canToggle ? (
              <a
                href="#"
                onClickCapture={(event) => event.preventDefault()}
                onClick={() => void toggleRole(record)}
              >
                {t(
                  record.enabled
                    ? 'pages.security.role.actions.disable'
                    : 'pages.security.role.actions.enable'
                )}
              </a>
            ) : (
              <span className={disabledClass} aria-disabled="true">
                {t(
                  record.enabled
                    ? 'pages.security.role.actions.disable'
                    : 'pages.security.role.actions.enable'
                )}
              </span>
            )}
            {canDelete ? (
              <a
                href="#"
                className={cx(styles.dangerAction)}
                onClickCapture={(event) => event.preventDefault()}
                onClick={() => deleteRecord(record)}
              >
                {t('pages.security.role.actions.delete')}
              </a>
            ) : (
              <span className={disabledClass} aria-disabled="true">
                {t('pages.security.role.actions.delete')}
              </span>
            )}
          </Space>
        );
      }
    }
  ];

  if (editingRole !== undefined) {
    return (
      <RoleForm
        key={editingRole === 'create' ? 'create' : editingRole.id}
        role={editingRole === 'create' ? undefined : editingRole}
        onCancel={() => setEditingRole(undefined)}
        onSaved={() => {
          setEditingRole(undefined);
          setListRevision((value) => value + 1);
        }}
      />
    );
  }

  return (
    <PageContainer content={<span>{t('pages.security.role.desc')}</span>}>
      <ProCard>
        <ProTable<AdminRoleResult, RoleListQuery>
          key={listRevision}
          rowKey="id"
          actionRef={actionRef}
          columns={columns}
          request={async (params) => {
            const { list, total } = await getRoleList({
              current: params.current,
              pageSize: params.pageSize,
              name: typeof params.name === 'string' ? params.name : undefined
            });
            return { data: list, success: true, total };
          }}
          search={{ labelWidth: 'auto' }}
          options={false}
          pagination={{ defaultPageSize: 10 }}
          dateFormatter="string"
          scroll={{ x: 1100 }}
          toolBarRender={() =>
            canManage
              ? [
                  <Button
                    key="create"
                    icon={<PlusOutlined />}
                    type="primary"
                    onClick={() => setEditingRole('create')}
                  >
                    {t('pages.security.role.create')}
                  </Button>
                ]
              : []
          }
        />
      </ProCard>
    </PageContainer>
  );
};

export default RolePage;
