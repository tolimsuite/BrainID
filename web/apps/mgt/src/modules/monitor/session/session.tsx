import { QuestionCircleOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Badge, Popconfirm, Space, Table } from 'antd';
import { useRef } from 'react';
import type { ReactElement } from 'react';

import type { SessionList as SessionRow } from './data';
import { getSessionList, removeSessions } from './service';

export const Session = (): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const { message, modal } = App.useApp();

  const columns: ProColumns<SessionRow>[] = [
    {
      title: t('pages.other.session.column.session_id'),
      dataIndex: 'sessionId',
      ellipsis: true,
      copyable: true,
      align: 'center',
      width: 150,
      fixed: 'left',
      search: false
    },
    {
      title: t('pages.other.session.column.username'),
      dataIndex: 'username',
      ellipsis: true,
      width: 120,
      fieldProps: { autoComplete: 'off' }
    },
    {
      title: t('pages.other.session.column.user_type'),
      ellipsis: true,
      dataIndex: 'userType',
      width: 100,
      valueType: 'select',
      valueEnum: {
        admin: { text: t('pages.other.session.column.user_type.admin') },
        user: { text: t('pages.other.session.column.user_type.user') }
      }
    },
    {
      title: t('pages.other.session.column.ip'),
      width: 130,
      dataIndex: 'ip',
      ellipsis: true,
      search: false,
      renderText: (_, record) =>
        record.geoLocation?.ip ? (
          <Badge status="success" text={record.geoLocation.ip} />
        ) : (
          <Badge status="error" text={t('pages.other.session.column.unknown')} />
        )
    },
    {
      title: t('pages.other.session.column.geo_location'),
      width: 120,
      ellipsis: true,
      search: false,
      renderText: (_, record) => {
        const geo = record.geoLocation;
        return (
          (geo?.countryName &&
            geo?.provinceName &&
            geo?.cityName &&
            `${geo.countryName}.${geo.provinceName}.${geo.cityName}`) ||
          '-'
        );
      }
    },
    {
      title: t('pages.other.session.column.device_type'),
      ellipsis: true,
      width: 110,
      search: false,
      renderText: (_, record) => record.userAgent?.deviceType || '-'
    },
    {
      title: t('pages.other.session.column.platform'),
      ellipsis: true,
      width: 110,
      search: false,
      renderText: (_, record) =>
        record.userAgent?.platform && record.userAgent?.platformVersion
          ? `${record.userAgent.platform} ${record.userAgent.platformVersion}`
          : '-'
    },
    {
      title: t('pages.other.session.column.browser'),
      ellipsis: true,
      width: 110,
      search: false,
      renderText: (_, record) => {
        const browser = record.userAgent?.browser;
        if (!browser) {
          return '-';
        }
        const majorVersion = record.userAgent?.browserMajorVersion;
        return majorVersion && majorVersion !== '0'
          ? `${browser} ${majorVersion}`
          : browser;
      }
    },
    {
      title: t('pages.other.session.column.login_time'),
      ellipsis: true,
      dataIndex: 'loginTime',
      align: 'center',
      width: 200,
      valueType: 'dateTime',
      search: false
    },
    {
      title: t('pages.other.session.column.last_request'),
      ellipsis: true,
      dataIndex: 'lastRequest',
      width: 170,
      valueType: 'dateTime',
      search: false
    },
    {
      title: t('app.option'),
      valueType: 'option',
      width: 110,
      align: 'center',
      fixed: 'right',
      render: (_, row) => (
        <Space>
          <a
            key="remove"
            style={{ color: 'red' }}
            onClick={(event) => {
              event.stopPropagation();
              const confirmed = modal.error({
                title: t('pages.other.session.column.option.delete_confirm_title'),
                content: t('pages.other.session.column.option.delete_confirm_content'),
                okText: t('app.confirm'),
                centered: true,
                okType: 'primary',
                okCancel: true,
                cancelText: t('app.cancel'),
                onOk: async () => {
                  const { success } = await removeSessions(row.sessionId);
                  if (success) {
                    confirmed.destroy();
                    message.success(t('app.operation_success'));
                    actionRef.current?.reload();
                  }
                }
              });
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('pages.other.session.column.option.delete')}
          </a>
        </Space>
      )
    }
  ];

  return (
    <PageContainer content={<span>{t('pages.other.session.desc')}</span>}>
      <ProTable<SessionRow>
        options={{ density: false, setting: true, reload: true }}
        scroll={{ x: 700 }}
        search={{}}
        columns={columns}
        rowSelection={{
          selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
        }}
        tableAlertRender={({ selectedRowKeys, onCleanSelected }) => (
          <Space size={24}>
            <span>
              {t('app.selected')} {selectedRowKeys.length} {t('app.item')}
              <a style={{ marginLeft: 8 }} onClick={onCleanSelected} href="#" onClickCapture={(event) => event.preventDefault()}>
                {t('app.deselect')}
              </a>
            </span>
          </Space>
        )}
        tableAlertOptionRender={({ selectedRowKeys, onCleanSelected }) => (
          <Space size={16}>
            <Popconfirm
              title={t('pages.other.session.batch-delete.confirm')}
              placement="bottomRight"
              icon={<QuestionCircleOutlined style={{ color: 'red' }} />}
              onConfirm={async () => {
                const { success } = await removeSessions(selectedRowKeys.join(','));
                if (success) {
                  message.success(t('app.operation_success'));
                  onCleanSelected();
                  actionRef.current?.reload();
                }
              }}
              okText={t('app.yes')}
              cancelText={t('app.no')}
              key="offline"
            >
              <a key="remove" style={{ color: 'red' }} href="#" onClickCapture={(event) => event.preventDefault()}>
                {t('pages.other.session.batch-delete')}
              </a>
            </Popconfirm>
          </Space>
        )}
        actionRef={actionRef}
        pagination={{ defaultPageSize: 10 }}
        form={{
          syncToUrl: (values, type) => {
            if (type === 'get') {
              return { ...values };
            }
            return values;
          }
        }}
        request={async (params) => {
          const { list, total } = await getSessionList({
            current: params.current,
            pageSize: params.pageSize,
            username: params.username as string | undefined,
            userType: params.userType as string | undefined
          });
          return { data: list, success: true, total };
        }}
        rowKey="sessionId"
        dateFormatter="string"
      />
    </PageContainer>
  );
};

export default Session;
