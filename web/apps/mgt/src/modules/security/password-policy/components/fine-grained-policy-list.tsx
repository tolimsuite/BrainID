import { PlusOutlined } from '@ant-design/icons';
import type { PasswordPolicyResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProCard, ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import PolicyForm from './policy-form';
import {
  deletePasswordPolicy,
  disablePasswordPolicy,
  enablePasswordPolicy,
  getAllPasswordPolicyIds,
  getPasswordPolicyList,
  sortPasswordPolicies
} from '../service';
import useStyles from '../style';

export const FineGrainedPolicyList = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { styles, cx } = useStyles();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('security:password_policy:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [editingPolicy, setEditingPolicy] = useState<PasswordPolicyResult | 'create'>();
  const [listRevision, setListRevision] = useState(0);
  const [rows, setRows] = useState<PasswordPolicyResult[]>([]);

  const togglePolicy = async (record: PasswordPolicyResult): Promise<void> => {
    const id = record.id;
    if (!id) {
      return;
    }
    const { success } = record.enabled
      ? await disablePasswordPolicy(id)
      : await enablePasswordPolicy(id);
    if (success) {
      message.success(
        t('pages.setting.security.password_policy.fine_grained.actions.status_success')
      );
      actionRef.current?.reload();
    } else {
      message.error(t('pages.setting.security.password_policy.fine_grained.actions.save_failed'));
    }
  };

  const deleteRecord = (record: PasswordPolicyResult): void => {
    const id = record.id;
    if (!id) {
      return;
    }
    modal.error({
      title: t('pages.setting.security.password_policy.fine_grained.actions.delete_title'),
      content: t(
        'pages.setting.security.password_policy.fine_grained.actions.delete_confirm',
        { name: record.name ?? '' }
      ),
      okText: t('app.confirm'),
      okType: 'primary',
      cancelText: t('app.cancel'),
      centered: true,
      okCancel: true,
      onOk: async () => {
        const { success } = await deletePasswordPolicy(id);
        if (success) {
          message.success(
            t('pages.setting.security.password_policy.fine_grained.actions.delete_success')
          );
          actionRef.current?.reload();
        } else {
          message.error(
            t('pages.setting.security.password_policy.fine_grained.actions.save_failed')
          );
        }
      }
    });
  };

  const movePolicy = async (record: PasswordPolicyResult, offset: -1 | 1): Promise<void> => {
    const id = record.id;
    if (!id) {
      return;
    }
    const index = rows.findIndex((item) => item.id === id);
    const target = index + offset;
    if (index < 0 || target < 0 || target >= rows.length) {
      return;
    }
    const ids = await getAllPasswordPolicyIds();
    const currentIndex = ids.indexOf(id);
    const targetIndex = currentIndex + offset;
    if (currentIndex < 0 || targetIndex < 0 || targetIndex >= ids.length) {
      return;
    }
    [ids[currentIndex], ids[targetIndex]] = [ids[targetIndex], ids[currentIndex]];
    const { success } = await sortPasswordPolicies(ids);
    if (success) {
      message.success(
        t('pages.setting.security.password_policy.fine_grained.actions.sort_success')
      );
      actionRef.current?.reload();
    } else {
      message.error(t('pages.setting.security.password_policy.fine_grained.actions.save_failed'));
    }
  };

  const columns: ProColumns<PasswordPolicyResult>[] = [
    {
      title: t('pages.setting.security.password_policy.fine_grained.columns.name'),
      dataIndex: 'name',
      ellipsis: true,
      fieldProps: {
        placeholder: t(
          'pages.setting.security.password_policy.fine_grained.search.name.placeholder'
        )
      }
    },
    {
      title: t('pages.setting.security.password_policy.fine_grained.columns.description'),
      dataIndex: 'description',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.setting.security.password_policy.fine_grained.columns.priority'),
      dataIndex: 'priority',
      width: 90,
      search: false
    },
    {
      title: t('pages.setting.security.password_policy.fine_grained.columns.user_scope'),
      dataIndex: 'userScope',
      width: 150,
      search: false,
      render: (_, row) =>
        row.userScope === 'CUSTOM'
          ? t(
              'pages.setting.security.password_policy.fine_grained.columns.user_scope.custom',
              { count: row.subjects?.length ?? 0 }
            )
          : t(
              'pages.setting.security.password_policy.fine_grained.columns.user_scope.all_users'
            )
    },
    {
      title: t('pages.setting.security.password_policy.fine_grained.columns.enabled'),
      dataIndex: 'enabled',
      width: 100,
      valueEnum: {
        true: { text: t('pages.setting.security.password_policy.fine_grained.columns.enabled.yes') },
        false: {
          text: t('pages.setting.security.password_policy.fine_grained.columns.enabled.no')
        }
      }
    },
    {
      title: t('pages.setting.security.password_policy.fine_grained.columns.update_time'),
      dataIndex: 'updateTime',
      valueType: 'dateTime',
      width: 180,
      search: false
    },
    {
      title: t('pages.setting.security.password_policy.fine_grained.columns.actions'),
      valueType: 'option',
      key: 'option',
      width: 320,
      fixed: 'right',
      search: false,
      render: (_, record) => {
        if (!canManage) {
          return '-';
        }
        const index = rows.findIndex((item) => item.id === record.id);
        const canMoveUp = index > 0;
        const canMoveDown = index >= 0 && index < rows.length - 1;
        return (
          <Space size="small" wrap>
            <a
              key="edit"
              href="#"
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => setEditingPolicy(record)}
            >
              {t('pages.setting.security.password_policy.fine_grained.actions.edit')}
            </a>
            <a
              key="toggle"
              href="#"
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => void togglePolicy(record)}
            >
              {t(
                record.enabled
                  ? 'pages.setting.security.password_policy.fine_grained.actions.disable'
                  : 'pages.setting.security.password_policy.fine_grained.actions.enable'
              )}
            </a>
            <a
              key="move-up"
              href="#"
              aria-disabled={!canMoveUp}
              className={cx(!canMoveUp && styles.disabledLink)}
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => {
                if (canMoveUp) {
                  void movePolicy(record, -1);
                }
              }}
            >
              {t('pages.setting.security.password_policy.fine_grained.actions.move_up')}
            </a>
            <a
              key="move-down"
              href="#"
              aria-disabled={!canMoveDown}
              className={cx(!canMoveDown && styles.disabledLink)}
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => {
                if (canMoveDown) {
                  void movePolicy(record, 1);
                }
              }}
            >
              {t('pages.setting.security.password_policy.fine_grained.actions.move_down')}
            </a>
            <a
              key="delete"
              href="#"
              className={styles.dangerLink}
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => deleteRecord(record)}
            >
              {t('pages.setting.security.password_policy.fine_grained.actions.delete')}
            </a>
          </Space>
        );
      }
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
      <ProTable<PasswordPolicyResult>
        key={listRevision}
        rowKey="id"
        actionRef={actionRef}
        columns={columns}
        request={async (params) => {
          const { list, total } = await getPasswordPolicyList({
            current: params.current,
            pageSize: params.pageSize,
            name: typeof params.name === 'string' ? params.name : undefined,
            enabled:
              params.enabled === undefined
                ? undefined
                : params.enabled === true || params.enabled === 'true'
          });
          setRows(list);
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
                  onClick={() => setEditingPolicy('create')}
                >
                  {t('pages.setting.security.password_policy.fine_grained.create')}
                </Button>
              ]
            : []
        }
      />
    </ProCard>
  );
};

export default FineGrainedPolicyList;
