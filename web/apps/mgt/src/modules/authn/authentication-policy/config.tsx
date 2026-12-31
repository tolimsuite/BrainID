import { PlusOutlined } from '@ant-design/icons';
import type { AuthenticationPolicyResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { useAdministratorPermission } from '@/components/administrator-permission';
import { ProCard, ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import PolicyForm from './components/policy-form';
import { deletePolicy, disablePolicy, enablePolicy, getPolicyList } from './service';

export const AuthenticationPolicyConfig = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('authn:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [editingPolicy, setEditingPolicy] = useState<AuthenticationPolicyResult | 'create'>();
  const [listRevision, setListRevision] = useState(0);

  const togglePolicy = async (record: AuthenticationPolicyResult): Promise<void> => {
    const id = record.id;
    if (!id) {
      return;
    }
    const { success } = record.enabled ? await disablePolicy(id) : await enablePolicy(id);
    if (success) {
      message.success(t('pages.authn.authentication_policy.columns.actions.status_success'));
      actionRef.current?.reload();
    } else {
      message.error(t('pages.authn.authentication_policy.form.save_failed'));
    }
  };

  const deleteRecord = (record: AuthenticationPolicyResult): void => {
    const id = record.id;
    if (!id) {
      return;
    }
    modal.error({
      title: t('pages.authn.authentication_policy.columns.actions.delete_title'),
      content: t('pages.authn.authentication_policy.columns.actions.delete_confirm', {
        name: record.name ?? ''
      }),
      okText: t('app.confirm'),
      okType: 'primary',
      cancelText: t('app.cancel'),
      centered: true,
      okCancel: true,
      onOk: async () => {
        const { success } = await deletePolicy(id);
        if (success) {
          message.success(t('pages.authn.authentication_policy.columns.actions.delete_success'));
          actionRef.current?.reload();
        } else {
          message.error(t('pages.authn.authentication_policy.form.save_failed'));
        }
      }
    });
  };

  const columns: ProColumns<AuthenticationPolicyResult>[] = [
    {
      title: t('pages.authn.authentication_policy.columns.name'),
      dataIndex: 'name',
      ellipsis: true,
      fieldProps: {
        placeholder: t('pages.authn.authentication_policy.search.name.placeholder')
      }
    },
    {
      title: t('pages.authn.authentication_policy.columns.priority'),
      dataIndex: 'priority',
      width: 90,
      search: false
    },
    {
      title: t('pages.authn.authentication_policy.columns.effect'),
      dataIndex: 'effect',
      width: 110,
      search: false,
      valueEnum: {
        ALLOW: { text: t('pages.authn.authentication_policy.effect.allow') },
        DENY: { text: t('pages.authn.authentication_policy.effect.deny') }
      }
    },
    {
      title: t('pages.authn.authentication_policy.columns.user_scope'),
      dataIndex: 'userScope',
      search: false,
      render: (_, row) =>
        row.userScope === 'CUSTOM'
          ? t('pages.authn.authentication_policy.columns.user_scope.custom', {
              count: row.subjects?.length ?? 0
            })
          : t('pages.authn.authentication_policy.columns.user_scope.all_users')
    },
    {
      title: t('pages.authn.authentication_policy.columns.require_mfa'),
      dataIndex: 'requireMfa',
      width: 100,
      search: false,
      render: (_, row) =>
        row.requireMfa
          ? t('pages.authn.authentication_policy.columns.require_mfa.yes')
          : t('pages.authn.authentication_policy.columns.require_mfa.no')
    },
    {
      title: t('pages.authn.authentication_policy.columns.enabled'),
      dataIndex: 'enabled',
      width: 90,
      search: false,
      valueEnum: {
        true: { text: t('pages.authn.authentication_policy.columns.enabled.yes') },
        false: { text: t('pages.authn.authentication_policy.columns.enabled.no') }
      }
    },
    {
      title: t('pages.authn.authentication_policy.columns.update_time'),
      dataIndex: 'updateTime',
      valueType: 'dateTime',
      width: 180,
      search: false
    },
    {
      title: t('pages.authn.authentication_policy.columns.actions'),
      valueType: 'option',
      key: 'option',
      width: 180,
      fixed: 'right',
      search: false,
      render: (_, record) =>
        canManage ? (
        <Space>
          <a
            key="edit"
            href="#"
            onClickCapture={(event) => event.preventDefault()}
            onClick={() => setEditingPolicy(record)}
          >
            {t('pages.authn.authentication_policy.columns.actions.edit')}
          </a>
          <a
            key="toggle"
            href="#"
            onClickCapture={(event) => event.preventDefault()}
            onClick={() => void togglePolicy(record)}
          >
            {t(
              record.enabled
                ? 'pages.authn.authentication_policy.columns.actions.disable'
                : 'pages.authn.authentication_policy.columns.actions.enable'
            )}
          </a>
          <a
            key="delete"
            href="#"
            style={{ color: 'red' }}
            onClickCapture={(event) => event.preventDefault()}
            onClick={() => deleteRecord(record)}
          >
            {t('pages.authn.authentication_policy.columns.actions.delete')}
          </a>
        </Space>
        ) : (
          '-'
        )
    }
  ];

  if (editingPolicy !== undefined) {
    return (
      <PolicyForm
        key={editingPolicy === 'create' ? 'create' : editingPolicy.id}
        policy={editingPolicy === 'create' ? undefined : editingPolicy}
        onCancel={() => setEditingPolicy(undefined)}
        onSaved={() => {
          setEditingPolicy(undefined);
          setListRevision((value) => value + 1);
        }}
      />
    );
  }

  return (
    <ProCard>
      <ProTable<AuthenticationPolicyResult>
        key={listRevision}
        rowKey="id"
        actionRef={actionRef}
        columns={columns}
        request={async (params) => {
          const { list, total } = await getPolicyList({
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
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  key="create"
                  icon={<PlusOutlined />}
                  type="primary"
                  onClick={() => setEditingPolicy('create')}
                >
                  {t('pages.authn.authentication_policy.create')}
                </Button>
              ]
            : []
        }
      />
    </ProCard>
  );
};

export default AuthenticationPolicyConfig;
