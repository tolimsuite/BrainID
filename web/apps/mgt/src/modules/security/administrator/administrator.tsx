import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer, UserAvatar } from '@brainid/site-ui';
import { ProTable, TableDropdown } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Badge, Button, Space, Switch, Table, Tag } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import AssignRoles from './components/assign-roles';
import CreateAdministrator from './components/create-administrator';
import ResetAdministratorPassword from './components/reset-administrator-password';
import UpdateAdministrator from './components/update-administrator';
import type { Administrator, AdministratorListQuery } from './data';
import {
  assignRoles,
  createAdministrator,
  deleteAdministrator,
  disableAdministrator,
  enableAdministrator,
  getAdministratorList,
  resetAdministratorPassword,
  updateAdministrator
} from './service';

export const AdministratorPage = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('security:administrator:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [addAdministratorVisible, setAddAdministratorVisible] = useState(false);
  const [editAdministratorVisible, setEditAdministratorVisible] = useState(false);
  const [resetPasswordVisible, setResetPasswordVisible] = useState(false);
  const [assignRolesVisible, setAssignRolesVisible] = useState(false);
  const [assignRolesTarget, setAssignRolesTarget] = useState<{
    id: string;
    roleIds?: string[];
  }>();
  const [id, setId] = useState<string>();
  const [loading, setLoading] = useState(false);

  const columns: ProColumns<Administrator>[] = [
    {
      title: t('pages.setting.administrator.table.columns.username'),
      dataIndex: 'username',
      ellipsis: true,
      width: 130,
      fixed: 'left',
      renderText: (_dom, record) => (
        <Space>
          <UserAvatar avatar={record.avatar} username={record.username ?? ''} />
          {record.username}
        </Space>
      )
    },
    {
      title: t('pages.setting.administrator.table.columns.full_name'),
      dataIndex: 'fullName',
      align: 'left',
      ellipsis: true
    },
    {
      title: t('pages.setting.administrator.table.columns.roles'),
      dataIndex: 'roles',
      search: false,
      width: 200,
      ellipsis: true,
      render: (_, row) => {
        const roles = row.roles ?? [];
        if (roles.length === 0) {
          return '-';
        }
        return (
          <Space size={[0, 4]} wrap>
            {roles.map((role) => (
              <Tag key={role.id ?? role.code ?? role.name}>
                {role.name ?? role.code ?? role.id}
              </Tag>
            ))}
          </Space>
        );
      }
    },
    {
      title: t('pages.setting.administrator.table.columns.phone'),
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
      title: t('pages.setting.administrator.table.columns.email'),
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
      title: t('pages.setting.administrator.table.columns.auth_total'),
      dataIndex: 'authTotal',
      search: false,
      render: (_dom, record) => <span>{record.authTotal ? record.authTotal : 0}</span>
    },
    {
      title: t('pages.setting.administrator.table.columns.last_auth_ip'),
      dataIndex: 'lastAuthIp',
      ellipsis: true,
      search: false,
      renderText: (_dom, record) => (
        <span>
          {record.lastAuthIp ? (
            <>
              <Badge status="success" />
              &nbsp;{record.lastAuthIp}
            </>
          ) : (
            <>
              <Badge status="error" />
              &nbsp;{t('app.unknown')}
            </>
          )}
        </span>
      )
    },
    {
      title: t('pages.setting.administrator.table.columns.last_auth_time'),
      dataIndex: 'lastAuthTime',
      ellipsis: true,
      align: 'center',
      search: false
    },
    {
      title: t('pages.setting.administrator.table.columns.status'),
      dataIndex: 'status',
      search: false,
      align: 'center',
      width: 150,
      render: (_dom, row) => (
        <Switch
          checked={row.status === 'enabled'}
          disabled={row.initialized || !canManage}
          onChange={async (checked, event) => {
            event.stopPropagation();
            if (checked) {
              modal.warning({
                title: t('pages.security.administrator.columns.option.enable_confirm_title'),
                content: t('pages.security.administrator.columns.option.enable_confirm_content'),
                okText: t('app.confirm'),
                okType: 'primary',
                cancelText: t('app.cancel'),
                centered: true,
                okCancel: true,
                onOk: async () => {
                  setLoading(true);
                  const { success } = await enableAdministrator(row.id ?? '').finally(() => {
                    setLoading(false);
                  });
                  if (success) {
                    message.success(t('app.operation_success'));
                    actionRef.current?.reload();
                  }
                }
              });
              return;
            }
            modal.warning({
              title: t('pages.security.administrator.columns.option.disable_confirm_title'),
              content: t('pages.security.administrator.columns.option.disable_confirm_content'),
              okText: t('app.confirm'),
              okType: 'primary',
              cancelText: t('app.cancel'),
              centered: true,
              okCancel: true,
              onOk: async () => {
                setLoading(true);
                const { success } = await disableAdministrator(row.id ?? '').finally(() => {
                  setLoading(false);
                });
                if (success) {
                  message.success(t('app.operation_success'));
                  actionRef.current?.reload();
                }
              }
            });
          }}
        />
      )
    },
    {
      title: t('pages.setting.administrator.table.columns.remark'),
      dataIndex: 'remark',
      search: false,
      ellipsis: true,
      align: 'left'
    },
    {
      title: t('pages.setting.administrator.table.columns.center'),
      align: 'center',
      valueType: 'option',
      width: 240,
      fixed: 'right',
      render: (_text, row) => {
        if (!canManage) {
          return '-';
        }
        return (
        <Space>
          <a
            key="update"
            onClick={() => {
              setId(row.id);
              setEditAdministratorVisible(true);
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('app.update')}
          </a>
          <a
            key="assign-roles"
            onClick={() => {
              const roleIds =
                row.roleIds && row.roleIds.length > 0
                  ? row.roleIds
                  : (row.roles ?? [])
                      .map((role) => role.id)
                      .filter((value): value is string => Boolean(value));
              setAssignRolesTarget({ id: row.id ?? '', roleIds });
              setAssignRolesVisible(true);
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('pages.setting.administrator.assign_roles')}
          </a>
          <a
            key="reset-password"
            onClick={() => {
              setId(row.id);
              setResetPasswordVisible(true);
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('pages.setting.administrator.table.columns.option.reset_password')}
          </a>
          <TableDropdown
            key="actionGroup"
            menus={[
              {
                key: 'delete',
                name: (
                  <a
                    href={row.initialized ? undefined : '#'}
                    aria-disabled={row.initialized}
                    onClickCapture={(event) => event.preventDefault()}
                    style={{
                      color: 'red',
                      pointerEvents: row.initialized ? 'none' : 'auto',
                      ...(row.initialized ? { opacity: 0.2 } : {})
                    }}
                    onClick={(e) => {
                      e.stopPropagation();
                      const confirmed = modal.error({
                        title: t(
                          'pages.security.administrator.columns.option.delete_confirm_title'
                        ),
                        content: t(
                          'pages.security.administrator.columns.option.delete_confirm_content'
                        ),
                        okText: t('app.confirm'),
                        centered: true,
                        okType: 'primary',
                        okCancel: true,
                        cancelText: t('app.cancel'),
                        onOk: async () => {
                          const { success } = await deleteAdministrator(row.id ?? '');
                          if (success) {
                            confirmed.destroy();
                            message.success(t('app.operation_success'));
                            actionRef.current?.reload();
                          }
                        }
                      });
                    }}
                  >
                    {t('app.delete')}
                  </a>
                )
              }
            ]}
          />
        </Space>
        );
      }
    }
  ];

  return (
    <PageContainer content={<span>{t('pages.setting.administrator.desc')}</span>}>
      <ProTable<Administrator, AdministratorListQuery>
        actionRef={actionRef}
        columns={columns}
        rowKey="id"
        pagination={{
          showQuickJumper: true,
          defaultPageSize: 10
        }}
        scroll={{ x: 1540 }}
        request={async (params) => {
          const { list, total } = await getAdministratorList(params);
          return {
            data: list,
            success: true,
            total
          };
        }}
        rowSelection={
          canManage
            ? {
                selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
              }
            : undefined
        }
        form={{
          syncToUrl: (values, type) => {
            if (type === 'get') {
              return { ...values };
            }
            return values;
          }
        }}
        loading={loading}
        onLoadingChange={(currentLoading) => {
          if (typeof currentLoading === 'boolean') {
            setLoading(currentLoading);
          }
        }}
        search={{}}
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  key="add"
                  type="primary"
                  onClick={() => {
                    setAddAdministratorVisible(true);
                  }}
                >
                  <PlusOutlined />
                  {t('pages.setting.administrator.add_administrator')}
                </Button>
              ]
            : []
        }
      />
      <CreateAdministrator
        open={addAdministratorVisible}
        onCancel={() => {
          setAddAdministratorVisible(false);
        }}
        onFinish={async (values) => {
          const { success } = await createAdministrator(values);
          if (success) {
            message.success(t('app.create_success'));
            actionRef.current?.reload();
          }
          setAddAdministratorVisible(false);
          return true;
        }}
      />
      <AssignRoles
        key={`assign-roles-${assignRolesTarget?.id ?? 'none'}`}
        open={assignRolesVisible}
        roleIds={assignRolesTarget?.roleIds}
        onCancel={() => {
          setAssignRolesVisible(false);
          setAssignRolesTarget(undefined);
        }}
        onFinish={async (roleIds) => {
          if (!assignRolesTarget?.id) {
            return false;
          }
          const { success } = await assignRoles(assignRolesTarget.id, roleIds);
          if (success) {
            message.success(t('app.update_success'));
            actionRef.current?.reload();
            setAssignRolesVisible(false);
            setAssignRolesTarget(undefined);
            return true;
          }
          message.error(t('app.update_fail'));
          return false;
        }}
      />
      {id && (
        <>
          <UpdateAdministrator
            open={editAdministratorVisible}
            id={id}
            onCancel={() => {
              setEditAdministratorVisible(false);
            }}
            onFinish={async (values) => {
              const { success } = await updateAdministrator(values);
              if (success) {
                message.success(t('app.update_success'));
                actionRef.current?.reload();
              }
              setEditAdministratorVisible(false);
              return true;
            }}
          />
          <ResetAdministratorPassword
            id={id}
            open={resetPasswordVisible}
            onCancel={() => {
              setResetPasswordVisible(false);
            }}
            onFinish={async (values) => {
              try {
                const { success } = await resetAdministratorPassword(values.id, values.password);
                if (success) {
                  message.success(t('app.update_success'));
                  actionRef.current?.reload();
                  setResetPasswordVisible(false);
                  return true;
                }
                message.error(t('app.update_fail'));
                return false;
              } catch {
                message.error(t('app.update_fail'));
                return false;
              }
            }}
          />
        </>
      )}
    </PageContainer>
  );
};

export default AdministratorPage;
