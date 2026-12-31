import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserSelect } from '@brainid/site-ui';
import type { AppAccountListResult } from '@brainid/api-client';
import {
  ModalForm,
  ProFormItem,
  ProFormSwitch,
  ProFormText,
  ProTable
} from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Form, Space, Switch, Table } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { AppProtocolType } from '../../../app-list/data';
import type { GetApp } from '../../data';
import {
  createAccount,
  fetchUsersByIds,
  getAppAccountList,
  removeAccount,
  searchUsers,
  updateAppAccountActivateDefault,
  updateAppAccountDeactivateDefault
} from '../../service';

function encodePassword(value: string): string {
  const bytes = new TextEncoder().encode(value);
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

export interface AppAccountProps {
  app: GetApp;
}

export const AppAccount = ({ app }: AppAccountProps): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [loading, setLoading] = useState(false);

  const columns: ProColumns<AppAccountListResult>[] = [
    {
      title: t('pages.app.config.detail.protocol_config.app_account.columns.username'),
      dataIndex: 'username',
      ellipsis: true,
      fixed: 'left'
    },
    {
      title: t('pages.app.config.detail.protocol_config.app_account.columns.account'),
      dataIndex: 'account',
      ellipsis: true
    },
    {
      title: t('pages.app.config.detail.protocol_config.app_account.columns.is_default'),
      dataIndex: 'defaulted',
      align: 'center',
      width: 100,
      search: false,
      render: (_, row) => (
        <Switch
          checked={row.defaulted}
          disabled={!canManage}
          onChange={async (checked, event) => {
            event.stopPropagation();
            setLoading(true);
            try {
              const result = checked
                ? await updateAppAccountActivateDefault(row.id ?? '')
                : await updateAppAccountDeactivateDefault(row.id ?? '');
              if (result?.success) {
                message.success(t('app.operation_success'));
                actionRef.current?.reload();
              }
            } finally {
              setLoading(false);
            }
          }}
        />
      )
    },
    {
      title: t('pages.app.config.detail.protocol_config.app_account.columns.create_time'),
      dataIndex: 'createTime',
      valueType: 'dateTime',
      align: 'center',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.app.config.detail.protocol_config.app_account.columns.option'),
      valueType: 'option',
      key: 'option',
      width: 80,
      align: 'center',
      render: (_, record) => {
        if (!canManage) {
          return '-';
        }
        return (
        <Space>
          <a
            key="remove"
            href="#"
            style={{ color: 'red' }}
            onClickCapture={(event) => event.preventDefault()}
            onClick={() => {
              modal.error({
                title: t(
                  'pages.app.config.detail.protocol_config.app_account.columns.remove_title'
                ),
                content: t(
                  'pages.app.config.detail.protocol_config.app_account.columns.remove_content'
                ),
                okText: t('app.confirm'),
                okType: 'primary',
                cancelText: t('app.cancel'),
                centered: true,
                okCancel: true,
                onOk: async () => {
                  setLoading(true);
                  const { success } = await removeAccount(record.id ?? '').finally(() => {
                    setLoading(false);
                  });
                  if (success) {
                    message.success(t('app.operation_success'));
                    actionRef.current?.reload();
                  }
                }
              });
            }}
          >
            {t('app.delete')}
          </a>
        </Space>
        );
      }
    }
  ];

  const createAccountForm = Form.useForm()[0];

  return (
    <ProTable<AppAccountListResult>
      columns={columns}
      actionRef={actionRef}
      scroll={{ x: 700 }}
      rowSelection={
        canManage
          ? {
              selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
            }
          : undefined
      }
      request={async (params) => {
        const { list, total } = await getAppAccountList({
          appId: app.id,
          current: params.current,
          pageSize: params.pageSize,
          username: params.username,
          account: params.account
        });
        return { data: list, success: true, total };
      }}
      params={{ appId: app.id }}
      rowKey="id"
      search={{}}
      options={false}
      loading={loading}
      onLoadingChange={(nextLoading) => {
        if (typeof nextLoading === 'boolean') {
          setLoading(nextLoading);
        }
      }}
      pagination={{
        defaultPageSize: 5,
        size: 'small',
        showSizeChanger: false
      }}
      dateFormatter="string"
      toolBarRender={() =>
        canManage
          ? [
              <ModalForm
                key="create"
                title={t(
                  'pages.app.config.detail.protocol_config.app_account.create_app_account'
                )}
                width={500}
                form={createAccountForm}
                scrollToFirstError
                trigger={
                  <Button icon={<PlusOutlined />} type="primary">
                    {t(
                      'pages.app.config.detail.protocol_config.app_account.create_app_account'
                    )}
                  </Button>
                }
                layout="vertical"
                autoFocusFirstInput
                preserve={false}
                modalProps={{
                  destroyOnHidden: true,
                  onCancel: () => {
                    createAccountForm.resetFields();
                  },
                  afterOpenChange: (open) => {
                    if (open) {
                      createAccountForm.setFieldValue('defaulted', false);
                      createAccountForm.setFieldValue('appId', app.id);
                    } else {
                      createAccountForm.resetFields();
                    }
                  }
                }}
                onFinish={async (values) => {
                  const formData = values as Record<string, string>;
                  const params = formData.password
                    ? { ...formData, password: encodePassword(formData.password) }
                    : formData;
                  const { success } = await createAccount({
                    appId: app.id,
                    userId: formData.userId,
                    account: formData.account,
                    password: params.password,
                    defaulted: Boolean(formData.defaulted)
                  } as never);
                  if (success) {
                    message.success(t('app.add_success'));
                    actionRef.current?.reload();
                    return true;
                  }
                  message.error(t('app.add_fail'));
                  return false;
                }}
              >
          <ProFormText hidden name="appId" />
          <ProFormItem
            label={t('pages.app.config.detail.protocol_config.app_account.columns.username')}
            name="userId"
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.user_id.rule.0.message'
                )
              }
            ]}
          >
            <UserSelect
              searchUsers={searchUsers}
              fetchUsersByIds={fetchUsersByIds}
              placeholder={t(
                'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.user_id.placeholder'
              )}
            />
          </ProFormItem>
          {app.protocol?.toLowerCase() === AppProtocolType.form ? (
            <>
              <ProFormText
                label={t(
                  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.account'
                )}
                name="account"
                placeholder={t(
                  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.account.rule.0.message'
                )}
                rules={[
                  {
                    required: true,
                    message: t(
                      'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.account.rule.0.message'
                    )
                  }
                ]}
              />
              <ProFormText.Password
                label={t(
                  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.password'
                )}
                name="password"
                placeholder={t(
                  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.password.rule.0.message'
                )}
                rules={[
                  {
                    required: true,
                    message: t(
                      'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.password.rule.0.message'
                    )
                  }
                ]}
              />
            </>
          ) : (
            <ProFormText
              label={t(
                'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.app_identity'
              )}
              name="account"
              placeholder={t(
                'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.app_identity.rule.0.message'
              )}
              rules={[
                {
                  required: true,
                  message: t(
                    'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.app_identity.rule.0.message'
                  )
                }
              ]}
            />
          )}
          <ProFormSwitch
            label={t(
              'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.is_default'
            )}
            name="defaulted"
            extra={t(
              'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.is_default.check'
            )}
            rules={[
              {
                required: true,
                message: t(
                  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.is_default.rule.0.message'
                )
              }
            ]}
          />
              </ModalForm>
            ]
          : []
      }
    />
  );
};

export default AppAccount;
