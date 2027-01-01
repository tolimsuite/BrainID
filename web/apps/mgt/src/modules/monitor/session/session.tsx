import { QuestionCircleOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Badge, Popconfirm, Space, Table, Tag, Tooltip } from 'antd';
import { useRef } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import type { SessionList as SessionRow } from './data';
import { collectSessionIds } from './model';
import { getSessionList, removeAllByUser, removeByDevice, removeSessions } from './service';
import useStyles from './style';

export const Session = (): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('session:manage');
  const { styles } = useStyles();

  const confirmTerminateDevice = (userId: string, deviceId: string): void => {
    modal.error({
      title: t('pages.other.session.column.option.terminate_device_confirm_title'),
      content: t('pages.other.session.column.option.terminate_device_confirm_content'),
      okText: t('app.confirm'),
      centered: true,
      okType: 'primary',
      okCancel: true,
      cancelText: t('app.cancel'),
      onOk: async () => {
        const { success } = await removeByDevice({ userId, deviceId });
        if (success) {
          message.success(t('app.operation_success'));
          actionRef.current?.reload();
        }
      }
    });
  };

  const confirmTerminateAll = (userId?: string, username?: string): void => {
    modal.error({
      title: t('pages.other.session.column.option.terminate_all_confirm_title'),
      content: t('pages.other.session.column.option.terminate_all_confirm_content'),
      okText: t('app.confirm'),
      centered: true,
      okType: 'primary',
      okCancel: true,
      cancelText: t('app.cancel'),
      onOk: async () => {
        const { success } = await removeAllByUser({ userId, username });
        if (success) {
          message.success(t('app.operation_success'));
          actionRef.current?.reload();
        }
      }
    });
  };

  const renderTagList = (
    values: string[] | undefined,
    fallback: string | undefined,
    tooltip: string
  ): ReactElement | string => {
    const items = values?.length ? values : fallback ? [fallback] : [];
    if (!items.length) {
      return '-';
    }
    return (
      <Tooltip title={tooltip}>
        <Space size={4} wrap>
          {items.map((item, index) => (
            <Tag key={`${item}-${index}`}>{item}</Tag>
          ))}
        </Space>
      </Tooltip>
    );
  };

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
      title: t('pages.other.session.column.user_id'),
      dataIndex: 'userId',
      ellipsis: true,
      width: 150,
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
      title: t('pages.other.session.column.app_code'),
      dataIndex: 'appCode',
      ellipsis: true,
      width: 180,
      render: (_, record) =>
        renderTagList(
          record.appCodes,
          record.appCode,
          t('pages.other.session.column.app_code_tooltip')
        )
    },
    {
      title: t('pages.other.session.column.login_type'),
      dataIndex: 'loginType',
      ellipsis: true,
      width: 180,
      render: (_, record) =>
        renderTagList(
          record.loginTypes,
          record.loginType,
          t('pages.other.session.column.login_type_tooltip')
        )
    },
    {
      title: t('pages.other.session.column.device_id'),
      dataIndex: 'deviceId',
      ellipsis: true,
      width: 200,
      render: (_, record) => (
        <Space size={4} wrap>
          {renderTagList(
            record.deviceIds,
            record.deviceId,
            t('pages.other.session.column.device_id_tooltip')
          )}
          {record.current && (
            <Tooltip title={t('pages.other.session.column.current_device_tooltip')}>
              <Tag color="processing">
                {t('pages.other.session.column.current_device')}
              </Tag>
            </Tooltip>
          )}
        </Space>
      )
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
      width: 280,
      align: 'center',
      fixed: 'right',
      render: (_, row) => {
        if (!canManage) {
          return '-';
        }
        const userId = row.userId;
        const deviceId = row.deviceId;
        const deviceIds = row.deviceIds?.length ? row.deviceIds.join(',') : deviceId;
        const username = row.username;
        const sessionIds = row.sessionIds?.length ? row.sessionIds.join(',') : row.sessionId;
        return (
          <Space>
            <a
              key="remove"
              className={styles.dangerLink}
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
                    const { success } = await removeSessions(sessionIds);
                    if (success) {
                      confirmed.destroy();
                      message.success(t('app.operation_success'));
                      actionRef.current?.reload();
                    }
                  }
                });
              }}
              href="#"
              onClickCapture={(event) => event.preventDefault()}
            >
              {t('pages.other.session.column.option.delete')}
            </a>
            {userId && deviceIds && (
              <a
                key="remove-device"
                className={styles.dangerLink}
                onClick={(event) => {
                  event.stopPropagation();
                  confirmTerminateDevice(userId, deviceIds);
                }}
                href="#"
                onClickCapture={(event) => event.preventDefault()}
              >
                {t('pages.other.session.column.option.terminate_device')}
              </a>
            )}
            {(userId || username) && (
              <a
                key="remove-all"
                className={styles.dangerLink}
                title={t('pages.other.session.column.option.terminate_all_tooltip')}
                onClick={(event) => {
                  event.stopPropagation();
                  confirmTerminateAll(userId, username);
                }}
                href="#"
                onClickCapture={(event) => event.preventDefault()}
              >
                {t('pages.other.session.column.option.terminate_all')}
              </a>
            )}
          </Space>
        );
      }
    }
  ];

  return (
    <PageContainer content={<span>{t('pages.other.session.desc')}</span>}>
      <ProTable<SessionRow>
        options={{ density: false, setting: true, reload: true }}
        scroll={{ x: 1600 }}
        search={{ labelWidth: 'auto' }}
        columns={columns}
        rowSelection={
          canManage
            ? {
                selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
              }
            : undefined
        }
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
        tableAlertOptionRender={
          canManage
            ? ({ selectedRows, onCleanSelected }) => (
          <Space size={16}>
            <Popconfirm
              title={t('pages.other.session.batch-delete.confirm')}
              placement="bottomRight"
              icon={<QuestionCircleOutlined className={styles.dangerIcon} />}
              onConfirm={async () => {
                const sessionIds = collectSessionIds(selectedRows).join(',');
                if (!sessionIds) {
                  return;
                }
                const { success } = await removeSessions(sessionIds);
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
              <a key="remove" className={styles.dangerLink} href="#" onClickCapture={(event) => event.preventDefault()}>
                {t('pages.other.session.batch-delete')}
              </a>
            </Popconfirm>
          </Space>
        )
            : undefined
        }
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
            userType: params.userType as string | undefined,
            appCode: params.appCode as string | undefined,
            loginType: params.loginType as string | undefined,
            deviceId: params.deviceId as string | undefined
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
