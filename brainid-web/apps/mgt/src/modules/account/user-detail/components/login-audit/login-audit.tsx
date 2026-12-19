import { useTranslation } from '@brainid/site-i18n/react';
import type { UserLoginAuditListResult } from '@brainid/api-client';
import { ProTable } from '@ant-design/pro-components';
import type { ProColumns } from '@ant-design/pro-components';
import { Badge, Space, Tag } from 'antd';
import type { ReactElement } from 'react';

import { getLoginAuditList } from '../../../user-list/requests';
import { toApiSorts } from '@/utils';

const EventStatus = {
  success: 'success',
  fail: 'fail'
} as const;

export interface LoginAuditProps {
  userId: string;
}

export const LoginAudit = ({ userId }: LoginAuditProps): ReactElement => {
  const t = useTranslation();

  const columns: ProColumns<UserLoginAuditListResult>[] = [
    {
      title: t('pages.account.user_detail.login_audit.columns.app_name'),
      ellipsis: true,
      search: false,
      dataIndex: 'appName',
      fixed: 'left'
    },
    {
      title: t('pages.account.user_detail.login_audit.columns.client_ip'),
      dataIndex: 'clientIp',
      ellipsis: true,
      valueType: 'text',
      search: false,
      render: (_, item) =>
        item.clientIp ? (
          <Badge status="success" text={item.clientIp} />
        ) : (
          <Badge status="error" text={t('app.unknown')} />
        )
    },
    {
      title: t('pages.account.user_detail.login_audit.columns.platform'),
      ellipsis: true,
      dataIndex: 'platform',
      width: 110,
      search: false
    },
    {
      title: t('pages.account.user_detail.login_audit.columns.browser'),
      dataIndex: 'browser',
      search: false
    },
    {
      title: t('pages.account.user_detail.login_audit.columns.location'),
      dataIndex: 'location',
      search: false
    },
    {
      title: t('pages.account.user_detail.login_audit.columns.event_time'),
      dataIndex: 'eventTime',
      sorter: true,
      valueType: 'dateTime',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_detail.login_audit.columns.event_status'),
      dataIndex: 'eventStatus',
      search: false,
      align: 'center',
      render: (_, row) => (
        <Space>
          {row.eventStatus === EventStatus.success && (
            <Tag color="#87d068">{t('app.success')}</Tag>
          )}
          {row.eventStatus === EventStatus.fail && <Tag color="#f50">{t('app.fail')}</Tag>}
        </Space>
      )
    }
  ];

  return (
    <>
      <ProTable
        columns={columns}
        search={false}
        rowKey="id"
        scroll={{ x: 900 }}
        request={async (params, sort) => {
          const result = await getLoginAuditList(
            userId,
            params.current,
            params.pageSize,
            toApiSorts(sort)
          );
          return {
            data: result.list ?? [],
            success: true,
            total: result.total ?? 0
          };
        }}
        pagination={{ pageSize: 10 }}
      />
    </>
  );
};

export default LoginAudit;
