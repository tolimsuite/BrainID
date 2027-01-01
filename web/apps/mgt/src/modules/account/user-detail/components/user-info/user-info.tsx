import { useTranslation } from '@brainid/site-i18n/react';
import type { UserIdpBindListResult, UserResult, UserUpdateParam } from '@brainid/api-client';
import {
  ProCard,
  ProDescriptions,
  ProTable
} from '@ant-design/pro-components';
import type { ActionType, ProColumns, ProDescriptionsColumn } from '@ant-design/pro-components';
import { App, Avatar, Skeleton, Space, Tag, Typography } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';
import type { Dayjs } from 'dayjs';

import { useAdministratorPermission } from '@/components/administrator-permission';
import { CustomFieldsView, useCustomFieldDefinitions } from '@/components/custom-fields';
import { phoneIsValidFullNumber } from '@/utils/validators';

import { getUser, getUserIdpBind, unbindIdp, updateUser, userParamCheck } from '../../../user-list/requests';
import AccessStrategy from '../access-strategy';
import useStyle from './style';

const prefixCls = 'user-detail-info';

export interface UserInfoProps {
  userId: string;
}

export function toUserUpdateParam(record: UserResult): UserUpdateParam {
  const expire = record.expireDate as unknown;
  const expireDate =
    expire && typeof expire === 'object' && 'format' in expire
      ? (expire as Dayjs).format('YYYY-MM-DD')
      : (expire as string | undefined);
  return {
    id: record.id as string,
    fullName: record.fullName as string,
    nickName: record.nickName,
    phone: record.phone,
    email: record.email,
    remark: record.remark,
    expireDate,
    customFields: record.customFields
  };
}

export const UserInfo = ({ userId }: UserInfoProps): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { styles } = useStyle();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:user:manage');
  const [loading, setLoading] = useState(true);
  const [user, setUser] = useState<UserResult>();
  const actionRef = useRef<ActionType>(undefined);
  const canViewCustomFields = hasPermission('account:custom_field:view');
  const { definitions: customFieldDefinitions } = useCustomFieldDefinitions(
    'USER',
    true,
    canViewCustomFields
  );

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getUser(userId)
      .then((result) => {
        if (active && result) {
          setUser(result);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [userId]);

  const columns: ProColumns<UserIdpBindListResult>[] = [
    {
      title: t('pages.account.user_detail.user_info.columns.open_id'),
      dataIndex: 'openId',
      ellipsis: true,
      fixed: 'left'
    },
    {
      title: t('pages.account.user_detail.user_info.columns.idp_name'),
      dataIndex: 'idpName',
      search: false,
      width: 200
    },
    {
      title: t('pages.account.user_detail.user_info.columns.date_time'),
      dataIndex: 'bindTime',
      valueType: 'dateTime',
      align: 'center',
      width: 200,
      search: false
    },
    {
      title: t('pages.account.user_detail.user_info.columns.option'),
      align: 'center',
      valueType: 'option',
      fixed: 'right',
      width: 120,
      render: (_text, row) => {
        if (!canManage) {
          return '-';
        }
        return (
        <Space>
          <a
            key="remove"
            style={{ color: 'red' }}
            onClick={(event) => {
              event.stopPropagation();
              const confirmed = modal.warning({
                title: t('pages.account.user_detail.user_info.columns.option.unbind_title'),
                content: t('pages.account.user_detail.user_info.columns.option.unbind_content'),
                okText: t('app.confirm'),
                centered: true,
                okType: 'primary',
                okCancel: true,
                cancelText: t('app.cancel'),
                onOk: async () => {
                  const { success } = await unbindIdp(row.id ?? '');
                  if (success) {
                    confirmed.destroy();
                    message.success(t('app.operation_success'));
                    actionRef.current?.reload();
                  }
                }
              });
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('pages.account.user_detail.user_info.columns.option.unbind')}
          </a>
        </Space>
        );
      }
    }
  ];

  const onSave = async (
    _key: React.Key | React.Key[],
    record: UserResult
  ): Promise<boolean> => {
    try {
      const { success } = await updateUser(toUserUpdateParam(record));
      if (success) {
        const result = await getUser(userId);
        if (result) {
          setUser(result);
        }
        message.success(t('app.update_success'));
        return true;
      }
    } catch {
      message.error(t('app.operation_failed'));
    }
    return false;
  };

  const descriptionColumns: ProDescriptionsColumn<UserResult>[] = [
    {
      key: 'avatar',
      title: t('pages.account.user_detail.user_info.avatar'),
      dataIndex: 'avatar',
      editable: false,
      render: (_, row) =>
        row?.avatar ? (
          <Avatar size="small" src={row.avatar} />
        ) : (
          <Avatar
            style={{
              color: '#f56a00',
              backgroundColor: '#fde3cf',
              verticalAlign: 'small'
            }}
            size="small"
          >
            {row?.fullName?.substring(0, 1).toLocaleUpperCase()}
          </Avatar>
        )
    },
    {
      key: 'username',
      title: t('pages.account.user_detail.user_info.username'),
      dataIndex: 'username',
      editable: false,
      copyable: true
    },
    {
      key: 'nickName',
      title: t('pages.account.user_detail.user_info.nick_name'),
      dataIndex: 'nickName',
      formItemProps: {
        rules: [
          {
            required: true,
            message: t('pages.account.user_detail.user_info.nick_name.rule.0.message')
          }
        ]
      }
    },
    {
      key: 'fullName',
      title: t('pages.account.user_detail.user_info.full_name'),
      dataIndex: 'fullName',
      formItemProps: {
        rules: [
          {
            required: true,
            message: t('pages.account.user_detail.user_info.full_name.rule.0.message')
          }
        ]
      }
    },
    {
      key: 'status',
      title: t('pages.account.user_detail.user_info.status'),
      dataIndex: 'status',
      editable: false,
      valueEnum: {
        enabled: { text: t('app.enable'), status: 'Success' },
        disabled: { text: t('app.disable'), status: 'Error' },
        locked: { text: t('app.lock'), status: 'Warning' },
        expired_locked: {
          text: t('pages.account.user_detail.user_info.status.value_enum.expired_locked'),
          status: 'Warning',
          disabled: true
        },
        password_expired_locked: {
          text: t('pages.account.user_detail.user_info.status.value_enum.password_expired_locked'),
          status: 'Warning',
          disabled: true
        }
      }
    },
    {
      key: 'dataOrigin',
      title: t('pages.account.user_detail.user_info.data_origin'),
      dataIndex: 'dataOrigin',
      valueType: 'select',
      editable: false,
      valueEnum: {
        input: {
          text: t('pages.account.user_detail.user_info.data_origin.value_enum.input')
        },
        dingtalk: {
          text: t('pages.account.user_detail.user_info.data_origin.value_enum.dingtalk')
        },
        feishu: {
          text: t('pages.account.user_detail.user_info.data_origin.value_enum.feishu')
        }
      }
    },
    {
      key: 'id',
      title: t('pages.account.user_detail.user_info.id'),
      dataIndex: 'id',
      editable: false,
      copyable: true
    },
    {
      key: 'externalId',
      title: t('pages.account.user_detail.user_info.external_id'),
      dataIndex: 'externalId',
      editable: false,
      copyable: true
    },
    {
      key: 'phone',
      title: t('pages.account.user_detail.user_info.phone'),
      dataIndex: 'phone',
      copyable: true,
      formItemProps: {
        rules: [
          {
            validator: async (_rule: unknown, value: string) => {
              if (!value) {
                return Promise.resolve();
              }
              if (!phoneIsValidFullNumber(value)) {
                return Promise.reject(
                  new Error(t('pages.account.user_detail.user_info.phone.rule.0.message'))
                );
              }
              const { success, result } = await userParamCheck('PHONE', value, userId);
              if (!success) {
                return Promise.reject(new Error(t('app.operation_failed')));
              }
              if (!result) {
                return Promise.reject(
                  new Error(t('pages.account.user_detail.user_info.phone.rule.1.message'))
                );
              }
              return Promise.resolve();
            },
            validateTrigger: ['onBlur']
          }
        ]
      }
    },
    {
      key: 'email',
      title: t('pages.account.user_detail.user_info.email'),
      dataIndex: 'email',
      copyable: true,
      formItemProps: {
        rules: [
          {
            type: 'email',
            message: t('pages.account.user_detail.user_info.email.rule.0.message')
          },
          {
            validator: async (_rule: unknown, value: string) => {
              if (!value) {
                return Promise.resolve();
              }
              const { success, result } = await userParamCheck('EMAIL', value, userId);
              if (success && !result) {
                return Promise.reject(
                  new Error(t('pages.account.user_detail.user_info.email.rule.1.message'))
                );
              }
              return Promise.resolve();
            },
            validateTrigger: ['onBlur']
          }
        ]
      }
    },
    {
      key: 'authTotal',
      title: t('pages.account.user_detail.user_info.auth_total'),
      dataIndex: 'authTotal',
      editable: false
    },
    {
      key: 'lastAuthIp',
      title: t('pages.account.user_detail.user_info.last_auth_ip'),
      dataIndex: 'lastAuthIp',
      editable: false
    },
    {
      key: 'lastAuthTime',
      title: t('pages.account.user_detail.user_info.last_auth_time'),
      dataIndex: 'lastAuthTime',
      valueType: 'dateTime',
      editable: false
    },
    {
      key: 'expireDate',
      title: t('pages.account.user_detail.user_info.expire_date'),
      dataIndex: 'expireDate',
      valueType: 'date',
      formItemProps: {
        rules: [
          {
            required: true,
            message: t('pages.account.user_detail.user_info.expire_date.rule.0.message')
          }
        ]
      }
    },
    {
      key: 'createTime',
      title: t('pages.account.user_detail.user_info.create_time'),
      dataIndex: 'createTime',
      editable: false,
      valueType: 'dateTime'
    },
    {
      key: 'updateTime',
      title: t('pages.account.user_detail.user_info.update_time'),
      dataIndex: 'updateTime',
      editable: false,
      valueType: 'dateTime'
    },
    {
      key: 'remark',
      title: t('pages.account.user_detail.user_info.remark'),
      dataIndex: 'remark',
      valueType: 'textarea',
      fieldProps: {
        placeholder: t('pages.account.user_detail.user_info.remark'),
        rows: 2,
        autoComplete: 'off',
        showCount: true,
        maxLength: 20
      }
    }
  ];

  return (
    <div className={styles.main}>
      <ProCard
        style={{ height: '100%' }}
        title={t('pages.account.user_detail.user_info')}
      >
        <Skeleton loading={loading} active paragraph={{ rows: 8 }}>
          <div className={`${prefixCls}-descriptions`}>
            <ProDescriptions<UserResult>
              size="small"
              column={2}
              dataSource={user}
              editable={canManage ? { onSave } : undefined}
              columns={descriptionColumns}
            />
          </div>
          <div className={`${prefixCls}-section`}>
            <Typography.Title level={5}>
              {t('pages.account.user_detail.user_info.custom_fields')}
            </Typography.Title>
            <CustomFieldsView
              definitions={customFieldDefinitions}
              scope="USER"
              values={user?.customFields}
            />
          </div>
          {user?.positions && user.positions.length > 0 && (
            <div className={`${prefixCls}-section`}>
              <Typography.Title level={5}>
                {t('pages.account.user_detail.user_info.positions')}
              </Typography.Title>
              <Space wrap>
                {user.positions.map((position, index) => (
                  <Tag key={position.id ?? position.code ?? String(index)}>
                    {position.name ?? position.code ?? ''}
                  </Tag>
                ))}
              </Space>
            </div>
          )}
        </Skeleton>
      </ProCard>
      <br />
      <ProCard
        style={{ height: '100%' }}
        title={t('pages.account.user_detail.user_info.account_bound')}
        styles={{ body: { padding: 20 } }}
      >
        <ProTable
          rowKey="id"
          cardProps={{
            styles: { body: { margin: 0, padding: 0 } }
          }}
          search={false}
          actionRef={actionRef}
          pagination={false}
          columns={columns}
          request={async () => {
            const result = await getUserIdpBind(userId);
            return {
              data: result,
              success: true
            };
          }}
          toolbar={{ settings: [] }}
        />
      </ProCard>
      <br />
      <AccessStrategy userId={userId} />
    </div>
  );
};

export default UserInfo;
