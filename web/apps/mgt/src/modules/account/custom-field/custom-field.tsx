import { PlusOutlined } from '@ant-design/icons';
import type { CustomFieldResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProCard, ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space, Tag } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';
import type { CustomFieldScope, CustomFieldType } from '@/components/custom-fields';
import CustomFieldForm from './components/custom-field-form';
import type { CustomFieldListQuery } from './data';
import {
  deleteCustomField,
  disableCustomField,
  enableCustomField,
  getCustomFieldList
} from './service';
import useStyles from './style';

type CustomFieldQueryParams = Omit<CustomFieldListQuery, 'enabled'> & {
  enabled?: boolean | string;
  scope?: CustomFieldScope;
  keyword?: string;
};

const FIELD_TYPE_LABEL_KEYS: Record<CustomFieldType, string> = {
  TEXT: 'pages.account.custom_field.field_type.text',
  NUMBER: 'pages.account.custom_field.field_type.number',
  DATE: 'pages.account.custom_field.field_type.date',
  BOOLEAN: 'pages.account.custom_field.field_type.boolean',
  SELECT: 'pages.account.custom_field.field_type.select'
};

export const CustomFieldPage = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { styles } = useStyles();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:custom_field:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [editing, setEditing] = useState<CustomFieldResult | 'create'>();

  const toggleEnabled = async (record: CustomFieldResult): Promise<void> => {
    const id = record.id;
    if (!id) {
      return;
    }
    const { success } = record.enabled
      ? await disableCustomField(id)
      : await enableCustomField(id);
    if (success) {
      message.success(t('pages.account.custom_field.actions.status_success'));
      actionRef.current?.reload();
    } else {
      message.error(t('pages.account.custom_field.actions.operation_failed'));
    }
  };

  const deleteRecord = (record: CustomFieldResult): void => {
    const id = record.id;
    if (!id) {
      return;
    }
    modal.confirm({
      title: t('pages.account.custom_field.actions.delete_title'),
      content: t('pages.account.custom_field.actions.delete_confirm', {
        name: record.label ?? record.key ?? ''
      }),
      okText: t('app.confirm'),
      cancelText: t('app.cancel'),
      okType: 'danger',
      centered: true,
      onOk: async () => {
        const { success } = await deleteCustomField(id);
        if (success) {
          message.success(t('pages.account.custom_field.actions.delete_success'));
          actionRef.current?.reload();
        } else {
          message.error(t('pages.account.custom_field.actions.operation_failed'));
        }
      }
    });
  };

  const columns: ProColumns<CustomFieldResult>[] = [
    {
      title: t('pages.account.custom_field.columns.scope'),
      dataIndex: 'scope',
      width: 100,
      valueType: 'select',
      valueEnum: {
        USER: { text: t('pages.account.custom_field.scope.user') },
        ORGANIZATION: { text: t('pages.account.custom_field.scope.organization') }
      },
      render: (_, record) => (
        <Tag color={record.scope === 'ORGANIZATION' ? 'blue' : 'default'}>
          {t(
            record.scope === 'ORGANIZATION'
              ? 'pages.account.custom_field.scope.organization'
              : 'pages.account.custom_field.scope.user'
          )}
        </Tag>
      )
    },
    {
      title: t('pages.account.custom_field.columns.label'),
      dataIndex: 'label',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.custom_field.columns.key'),
      dataIndex: 'key',
      search: false,
      ellipsis: true,
      copyable: true
    },
    {
      title: t('pages.account.custom_field.columns.field_type'),
      dataIndex: 'fieldType',
      search: false,
      width: 120,
      render: (_, record) => t(FIELD_TYPE_LABEL_KEYS[record.fieldType])
    },
    {
      title: t('pages.account.custom_field.columns.required'),
      dataIndex: 'required',
      search: false,
      width: 80,
      render: (_, record) =>
        record.required
          ? t('pages.account.custom_field.common.yes')
          : t('pages.account.custom_field.common.no')
    },
    {
      title: t('pages.account.custom_field.columns.options'),
      dataIndex: 'options',
      search: false,
      render: (_, record) =>
        record.fieldType === 'SELECT' && (record.options ?? []).length > 0 ? (
          <Space wrap size={4}>
            {(record.options ?? []).map((option) => (
              <Tag key={option}>{option}</Tag>
            ))}
          </Space>
        ) : (
          '-'
        )
    },
    {
      title: t('pages.account.custom_field.columns.sort'),
      dataIndex: 'sort',
      search: false,
      width: 80
    },
    {
      title: t('pages.account.custom_field.columns.enabled'),
      dataIndex: 'enabled',
      width: 100,
      valueType: 'select',
      valueEnum: {
        true: { text: t('pages.account.custom_field.enabled.enabled') },
        false: { text: t('pages.account.custom_field.enabled.disabled') }
      },
      render: (_, record) =>
        record.enabled ? (
          <Tag color="success">{t('pages.account.custom_field.enabled.enabled')}</Tag>
        ) : (
          <Tag>{t('pages.account.custom_field.enabled.disabled')}</Tag>
        )
    },
    {
      title: t('pages.account.custom_field.columns.remark'),
      dataIndex: 'remark',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.custom_field.columns.create_time'),
      dataIndex: 'createTime',
      valueType: 'dateTime',
      search: false,
      width: 180
    },
    {
      title: t('pages.account.custom_field.search.keyword'),
      dataIndex: 'keyword',
      hideInTable: true,
      fieldProps: {
        placeholder: t('pages.account.custom_field.search.keyword.placeholder')
      }
    },
    {
      title: t('pages.account.custom_field.columns.actions'),
      valueType: 'option',
      key: 'option',
      width: 180,
      fixed: 'right',
      search: false,
      render: (_, record) =>
        canManage ? (
          <Space>
            <a
              href="#"
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => setEditing(record)}
            >
              {t('pages.account.custom_field.actions.edit')}
            </a>
            <a
              href="#"
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => void toggleEnabled(record)}
            >
              {t(
                record.enabled
                  ? 'pages.account.custom_field.actions.disable'
                  : 'pages.account.custom_field.actions.enable'
              )}
            </a>
            <a
              href="#"
              className={styles.dangerAction}
              onClickCapture={(event) => event.preventDefault()}
              onClick={() => deleteRecord(record)}
            >
              {t('pages.account.custom_field.actions.delete')}
            </a>
          </Space>
        ) : (
          '-'
        )
    }
  ];

  return (
    <PageContainer content={t('pages.account.custom_field.desc')}>
      <ProCard>
        <ProTable<CustomFieldResult, CustomFieldQueryParams>
          rowKey="id"
          actionRef={actionRef}
          columns={columns}
          search={{ labelWidth: 'auto' }}
          options={false}
          pagination={{ defaultPageSize: 10 }}
          dateFormatter="string"
          scroll={{ x: 1300 }}
          request={async (params) => {
            const enabled =
              params.enabled === undefined || params.enabled === ''
                ? undefined
                : params.enabled === true || params.enabled === 'true';
            const keyword =
              typeof params.keyword === 'string' && params.keyword.trim()
                ? params.keyword.trim()
                : undefined;
            const { list, total } = await getCustomFieldList({
              current: params.current,
              pageSize: params.pageSize,
              scope: params.scope,
              enabled,
              keyword
            });
            return { data: list, success: true, total };
          }}
          toolBarRender={() =>
            canManage
              ? [
                  <Button
                    key="create"
                    icon={<PlusOutlined />}
                    type="primary"
                    onClick={() => setEditing('create')}
                  >
                    {t('pages.account.custom_field.create')}
                  </Button>
                ]
              : []
          }
        />
      </ProCard>
      <CustomFieldForm
        key={editing === 'create' ? 'create' : (editing?.id ?? 'closed')}
        open={editing !== undefined}
        record={editing === 'create' ? undefined : editing}
        onCancel={() => setEditing(undefined)}
        onSaved={() => {
          setEditing(undefined);
          actionRef.current?.reload();
        }}
      />
    </PageContainer>
  );
};

export default CustomFieldPage;
