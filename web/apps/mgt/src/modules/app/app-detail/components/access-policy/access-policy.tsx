import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { OrgCascader, PositionSelect, UserGroupSelect, UserSelect } from '@brainid/site-ui';
import type {
  AppAccessPolicyResult,
  AppAccessPolicyCreateParam,
  OrganizationChildResult,
  OrganizationRootResult
} from '@brainid/api-client';
import {
  ModalForm,
  ProFormDependency,
  ProFormRadio,
  ProTable
} from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Form, Space, Switch, Table } from 'antd';
import { useCallback, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import type { GetApp } from '../../data';
import {
  createAppAccessPolicy,
  disableAppAccessPolicy,
  enableAppAccessPolicy,
  fetchPositions,
  fetchUserGroups,
  fetchUsersByIds,
  getAppAccessPolicyList,
  removeAppAccessPolicy,
  searchUsers
} from '../../service';
import { getChildOrganization, getRootOrganization } from '../../../../account/user-list/requests';

const AccessPolicyType = {
  USER: 'USER',
  USER_GROUP: 'USER_GROUP',
  ORGANIZATION: 'ORGANIZATION',
  POSITION: 'POSITION'
} as const;

type SubjectType = (typeof AccessPolicyType)[keyof typeof AccessPolicyType];

export function toAccessPolicySubjectIds(
  subjectType: SubjectType | undefined,
  value: unknown
): string[] {
  const selected = Array.isArray(value)
    ? value
    : value === undefined || value === null
      ? []
      : [value];
  if (subjectType === AccessPolicyType.ORGANIZATION) {
    const organizationId = selected[selected.length - 1];
    return organizationId === undefined ? [] : [String(organizationId)];
  }
  return selected.map(String);
}

export interface AccessPolicyProps {
  app: GetApp;
}

interface CreatePolicyFormValues {
  subjectType?: SubjectType;
  subjectIds?: unknown;
}

export const AccessPolicy = ({ app }: AccessPolicyProps): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [loading, setLoading] = useState<boolean>(false);
  const [createOpen, setCreateOpen] = useState(false);
  const [form] = Form.useForm<CreatePolicyFormValues>();

  const fetchOrgRoot = useCallback(async () => {
    const root: OrganizationRootResult | undefined = await getRootOrganization();
    if (!root) {
      return undefined;
    }
    return { id: root.id ?? '', name: root.name ?? '', isLeaf: root.isLeaf };
  }, []);

  const fetchOrgChildren = useCallback(async (id: string) => {
    const children: OrganizationChildResult[] = await getChildOrganization(id);
    return children.map((child) => ({
      id: child.id ?? '',
      name: child.name ?? '',
      isLeaf: child.isLeaf
    }));
  }, []);

  const columns: ProColumns<AppAccessPolicyResult>[] = [
    {
      title: t(
        'pages.app.config.detail.protocol_config.access_policy.columns.subject_name'
      ),
      dataIndex: 'subjectName',
      ellipsis: true,
      fixed: 'left'
    },
    {
      title: t(
        'pages.app.config.detail.protocol_config.access_policy.columns.subject_type'
      ),
      dataIndex: 'subjectType',
      valueType: 'select',
      ellipsis: true,
      valueEnum: {
        USER: {
          text: t(
            'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.user'
          )
        },
        USER_GROUP: {
          text: t(
            'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.user_group'
          )
        },
        ORGANIZATION: {
          text: t(
            'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.organization'
          )
        },
        POSITION: {
          text: t(
            'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.position'
          )
        }
      }
    },
    {
      title: t('pages.app.config.detail.protocol_config.access_policy.columns.enabled'),
      align: 'center',
      dataIndex: 'enabled',
      width: 100,
      search: false,
      valueEnum: {
        false: {
          text: t(
            'pages.app.config.detail.protocol_config.access_policy.columns.enabled.false'
          )
        },
        true: {
          text: t(
            'pages.app.config.detail.protocol_config.access_policy.columns.enabled.true'
          )
        }
      },
      render: (_, row) => (
        <Switch
          checked={row.enabled}
          disabled={!canManage}
          onChange={async (checked) => {
            if (checked) {
              modal.warning({
                title: t(
                  'pages.app.config.detail.protocol_config.access_policy.columns.enable_title'
                ),
                content: t(
                  'pages.app.config.detail.protocol_config.access_policy.columns.enable_content'
                ),
                okText: t('app.confirm'),
                okType: 'primary',
                cancelText: t('app.cancel'),
                centered: true,
                okCancel: true,
                onOk: async () => {
                  setLoading(true);
                  const { success } = await enableAppAccessPolicy(row.id ?? '').finally(() => {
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
            modal.confirm({
              title: t(
                'pages.app.config.detail.protocol_config.access_policy.columns.disable_title'
              ),
              content: t(
                'pages.app.config.detail.protocol_config.access_policy.columns.disable_content'
              ),
              okText: t('app.confirm'),
              okType: 'primary',
              cancelText: t('app.cancel'),
              centered: true,
              onOk: async () => {
                setLoading(true);
                const { success } = await disableAppAccessPolicy(row.id ?? '').finally(() => {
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
      title: t(
        'pages.app.config.detail.protocol_config.access_policy.columns.create_time'
      ),
      align: 'center',
      ellipsis: true,
      dataIndex: 'createTime',
      valueType: 'dateTime',
      search: false
    },
    {
      title: t('pages.app.config.detail.protocol_config.access_policy.columns.option'),
      valueType: 'option',
      key: 'option',
      width: 80,
      align: 'center',
      fixed: 'right',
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
                  'pages.app.config.detail.protocol_config.access_policy.columns.remove_title'
                ),
                content: t(
                  'pages.app.config.detail.protocol_config.access_policy.columns.remove_content'
                ),
                okText: t('app.confirm'),
                okType: 'primary',
                cancelText: t('app.cancel'),
                centered: true,
                okCancel: true,
                onOk: async () => {
                  setLoading(true);
                  const { success } = await removeAppAccessPolicy(record.id ?? '').finally(() => {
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
            {t('pages.app.config.detail.protocol_config.access_policy.cancel_policy')}
          </a>
        </Space>
        );
      }
    }
  ];

  return (
    <>
      <ProTable<AppAccessPolicyResult>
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
          const { list, total } = await getAppAccessPolicyList({
            appId: app.id,
            current: params.current,
            pageSize: params.pageSize,
            subjectName: params.subjectName,
            subjectType: params.subjectType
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
          defaultPageSize: 10
        }}
        dateFormatter="string"
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  key="add"
                  icon={<PlusOutlined />}
                  type="primary"
                  onClick={() => {
                    setCreateOpen(true);
                  }}
                >
                  {t('pages.app.config.detail.protocol_config.access_policy.create_policy')}
                </Button>
              ]
            : []
        }
      />
      <ModalForm<CreatePolicyFormValues>
        title={t('pages.app.config.detail.protocol_config.access_policy.create_policy')}
        width={600}
        open={createOpen}
        form={form}
        scrollToFirstError
        layout="horizontal"
        labelCol={{ span: 4 }}
        wrapperCol={{ span: 20 }}
        autoFocusFirstInput
        preserve={false}
        modalProps={{
          forceRender: true,
          destroyOnHidden: true,
          onCancel: () => {
            form.resetFields();
            setCreateOpen(false);
          }
        }}
        onFinish={async (values) => {
          const normalized = toAccessPolicySubjectIds(values.subjectType, values.subjectIds);
          const { success } = await createAppAccessPolicy({
            appId: app.id,
            subjectType: values.subjectType as AppAccessPolicyCreateParam['subjectType'],
            subjectIds: normalized
          });
          if (success) {
            message.success(t('app.operation_success'));
            setCreateOpen(false);
            actionRef.current?.reload();
            return true;
          }
          message.error(t('app.operation_fail'));
          return false;
        }}
      >
        <ProFormRadio.Group
          name="subjectType"
          label={t(
            'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type'
          )}
          initialValue={AccessPolicyType.USER}
          fieldProps={{
            onChange: () => {
              form.resetFields(['subjectIds']);
            }
          }}
          options={[
            {
              value: AccessPolicyType.USER,
              label: t(
                'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.user'
              )
            },
            {
              value: AccessPolicyType.USER_GROUP,
              label: t(
                'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.user_group'
              )
            },
            {
              value: AccessPolicyType.ORGANIZATION,
              label: t(
                'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.organization'
              )
            },
            {
              value: AccessPolicyType.POSITION,
              label: t(
                'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.position'
              )
            }
          ]}
          rules={[
            {
              required: true,
              message: t(
                'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.rule.0.message'
              )
            }
          ]}
        />
        <ProFormDependency name={['subjectType']}>
          {({ subjectType }: { subjectType?: SubjectType }) => {
            if (subjectType === AccessPolicyType.USER) {
              return (
                <Form.Item
                  label={t(
                    'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user'
                  )}
                  name="subjectIds"
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user.rule.0.message'
                      )
                    }
                  ]}
                >
                  <UserSelect
                    searchUsers={searchUsers}
                    fetchUsersByIds={fetchUsersByIds}
                    placeholder={t(
                      'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user.placeholder'
                    )}
                    mode="multiple"
                  />
                </Form.Item>
              );
            }
            if (subjectType === AccessPolicyType.USER_GROUP) {
              return (
                <Form.Item
                  label={t(
                    'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user_group'
                  )}
                  name="subjectIds"
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user_group.rule.0.message'
                      )
                    }
                  ]}
                >
                  <UserGroupSelect
                    fetchPage={fetchUserGroups}
                    placeholder={t(
                      'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user_group.rule.0.message'
                    )}
                    mode="multiple"
                  />
                </Form.Item>
              );
            }
            if (subjectType === AccessPolicyType.ORGANIZATION) {
              return (
                <Form.Item
                  label={t(
                    'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_organization'
                  )}
                  name="subjectIds"
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_organization.rule.0.message'
                      )
                    }
                  ]}
                >
                  <OrgCascader
                    fetchRoot={fetchOrgRoot}
                    fetchChildren={fetchOrgChildren}
                    placeholder={t(
                      'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_organization.rule.0.message'
                    )}
                  />
                </Form.Item>
              );
            }
            if (subjectType === AccessPolicyType.POSITION) {
              return (
                <Form.Item
                  label={t(
                    'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_position'
                  )}
                  name="subjectIds"
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_position.rule.0.message'
                      )
                    }
                  ]}
                >
                  <PositionSelect
                    fetchPositions={fetchPositions}
                    mode="multiple"
                    placeholder={t(
                      'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_position.placeholder'
                    )}
                  />
                </Form.Item>
              );
            }
            return <></>;
          }}
        </ProFormDependency>
      </ModalForm>
    </>
  );
};

export default AccessPolicy;
