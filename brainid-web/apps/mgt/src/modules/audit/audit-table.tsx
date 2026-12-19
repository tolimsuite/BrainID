import { CaretDownOutlined, CaretRightOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { Badge, Space, Tag } from 'antd';
import dayjs from 'dayjs';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import ExpandedCard from './components/expanded-card';
import type { AuditList, AuditTypeGroup } from './data';
import { EventStatus, UserType } from './data';
import { getAuditList, getAuditTypes } from './service';
import useStyles from './style';
import { toApiSorts } from '@/utils';

export interface AuditTableProps {
  userType: UserType;
  hideUsernameSearch?: boolean;
}

export const AuditTable = ({
  userType,
  hideUsernameSearch = false
}: AuditTableProps): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const [eventTypes, setEventTypes] = useState<AuditTypeGroup[]>();
  const { styles } = useStyles();

  useEffect(() => {
    let active = true;
    void getAuditTypes(userType).then((result) => {
      if (active) {
        setEventTypes(result);
      }
    });
    return () => {
      active = false;
    };
  }, [userType]);

  const columns: ProColumns<AuditList>[] = [
    {
      title: t('pages.audit.columns.event_type'),
      dataIndex: 'eventType',
      fixed: 'left',
      width: 130,
      ellipsis: true,
      valueType: 'select',
      fieldProps: {
        mode: 'multiple',
        showSearch: true,
        allowClear: true,
        maxTagCount: 'responsive',
        placeholder: t('pages.audit.columns.event_type.placeholder'),
        options: (eventTypes ?? []).map((group) => ({
          label: group.name,
          options: (group.types ?? []).map((type) => ({
            label: type.name,
            value: type.code
          }))
        }))
      }
    },
    {
      title: t('pages.audit.columns.username'),
      ellipsis: true,
      dataIndex: 'username',
      search: !hideUsernameSearch,
      fieldProps: {
        placeholder: t('pages.audit.columns.username.placeholder')
      }
    },
    {
      title: t('pages.audit.columns.geo_location'),
      dataIndex: 'geoLocation',
      ellipsis: true,
      valueType: 'text',
      search: false,
      render: (_, record) =>
        record.geoLocation ? (
          <Badge status="success" text={record.geoLocation.ip} />
        ) : (
          <Badge status="error" text={t('app.unknown')} />
        )
    },
    {
      title: t('pages.audit.columns.platform'),
      ellipsis: true,
      dataIndex: 'platform',
      search: false,
      render: (_, record) => record.userAgent?.platform
    },
    {
      title: t('pages.audit.columns.browser'),
      ellipsis: true,
      dataIndex: 'browser',
      search: false,
      render: (_, record) => record.userAgent?.browser
    },
    {
      title: t('pages.audit.columns.event_time'),
      sorter: true,
      defaultSortOrder: 'descend',
      ellipsis: true,
      align: 'center',
      dataIndex: 'eventTime',
      valueType: 'dateTimeRange',
      render: (_, record) =>
        record.eventTime ? dayjs(record.eventTime).format('YYYY-MM-DD HH:mm:ss') : '-',
      fieldProps: {
        showTime: {
          hideDisabledOptions: true,
          defaultValue: [dayjs('00:00:00', 'HH:mm:ss'), dayjs('23:59:59', 'HH:mm:ss')]
        },
        placeholder: [t('app.start_time'), t('app.end_time')],
        format: 'YYYY-MM-DD HH:mm:ss'
      }
    },
    {
      title: t('pages.audit.columns.event_status'),
      dataIndex: 'eventStatus',
      align: 'center',
      fixed: 'right',
      width: 100,
      valueEnum: {
        success: { text: t('app.success') },
        fail: { text: t('app.fail') }
      },
      renderText: (text) => (
        <Space>
          {text === EventStatus.success && <Tag color="#87d068">{t('app.success')}</Tag>}
          {text === EventStatus.fail && <Tag color="#e54545">{t('app.fail')}</Tag>}
        </Space>
      )
    }
  ];

  return (
    <ProTable<AuditList, Record<string, unknown>>
      columns={columns}
      scroll={{ x: 1200 }}
      pagination={{ showQuickJumper: true, defaultPageSize: 10 }}
      search={{}}
      expandable={{
        expandRowByClick: true,
        expandedRowClassName: () => styles.expandedRow,
        expandedRowRender: (record, index) => (
          <ExpandedCard record={record} index={index} type={userType} />
        ),
        expandIcon: ({ expanded, onExpand, record }) =>
          expanded ? (
            <CaretDownOutlined
              onClick={(event) => {
                onExpand(record, event);
              }}
            />
          ) : (
            <CaretRightOutlined
              onClick={(event) => {
                onExpand(record, event);
              }}
            />
          )
      }}
      actionRef={actionRef}
      params={{ userType }}
      request={async (params, sort) => {
        const eventTime = params.eventTime;
        const { list, total } = await getAuditList({
          userType,
          username: params.username as string | undefined,
          eventType: Array.isArray(params.eventType)
            ? (params.eventType as string[])
            : params.eventType
              ? [params.eventType as string]
              : undefined,
          eventStatus: params.eventStatus as string | undefined,
          eventTime:
            Array.isArray(eventTime) && eventTime.length === 2
              ? [
                  dayjs(eventTime[0] as never).format('YYYY-MM-DD HH:mm:ss'),
                  dayjs(eventTime[1] as never).format('YYYY-MM-DD HH:mm:ss')
                ]
              : undefined,
          current: params.current,
          pageSize: params.pageSize,
          sorts: toApiSorts(sort)
        });
        return { data: list, success: true, total };
      }}
      rowKey="id"
      dateFormatter="string"
    />
  );
};

export default AuditTable;
