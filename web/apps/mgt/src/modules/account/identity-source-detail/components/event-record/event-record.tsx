import { useTranslation } from '@brainid/site-i18n/react';
import type { IdentitySourceEventRecordListResult } from '@brainid/api-client';
import {
  CheckCircleOutlined,
  CloseCircleOutlined,
  ExclamationCircleOutlined
} from '@ant-design/icons';
import { ProTable } from '@ant-design/pro-components';
import type { ProColumns } from '@ant-design/pro-components';
import { Tag } from 'antd';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

import { getIdentitySourceEventRecordList } from '../../service';

const useStyle = createStyles(({ prefixCls }) => {
  const antCls = `.${prefixCls}`;
  return {
    main: {
      [`${antCls}-pro-table-list-toolbar-right`]: {
        flex: 'none'
      }
    }
  };
});

export interface EventRecordProps {
  identitySourceId: string;
}

export const EventRecord = ({ identitySourceId }: EventRecordProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyle();

  const columns: ProColumns<IdentitySourceEventRecordListResult>[] = [
    {
      title: t('pages.account.identity_source_detail.common.action_type'),
      dataIndex: 'actionType',
      align: 'center',
      ellipsis: true,
      width: 100,
      valueType: 'select',
      valueEnum: {
        insert: { text: t('app.create') },
        update: { text: t('app.update') },
        delete: { text: t('app.delete') }
      }
    },
    {
      title: t('pages.account.identity_source_detail.common.object_type'),
      dataIndex: 'objectType',
      align: 'center',
      valueType: 'select',
      width: 100,
      ellipsis: true,
      filterSearch: true,
      valueEnum: {
        user: {
          text: t(
            'pages.account.identity_source_detail.sync_history.columns.object_type.value_enum.user'
          )
        },
        organization: {
          text: t(
            'pages.account.identity_source_detail.sync_history.columns.object_type.value_enum.organization'
          )
        }
      }
    },
    {
      title: t('pages.account.identity_source_detail.common.object_id'),
      dataIndex: 'objectId',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.common.object_name'),
      dataIndex: 'objectName',
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.event_record.columns.event_time'),
      dataIndex: 'eventTime',
      align: 'center',
      search: false,
      ellipsis: true,
      valueType: 'dateTime'
    },
    {
      title: t('pages.account.identity_source_detail.common.desc'),
      dataIndex: 'desc',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.event_record.columns.status'),
      dataIndex: 'status',
      align: 'center',
      valueType: 'select',
      width: 80,
      valueEnum: {
        success: { text: t('app.success') },
        fail: { text: t('app.fail') },
        skip: { text: t('app.skip') }
      },
      renderText: (text) => (
        <>
          {text === 'success' && (
            <Tag icon={<CheckCircleOutlined />} color="#87d068">
              {t('app.success')}
            </Tag>
          )}
          {text === 'fail' && (
            <Tag icon={<CloseCircleOutlined />} color="#e54545">
              {t('app.fail')}
            </Tag>
          )}
          {text === 'skip' && (
            <Tag icon={<ExclamationCircleOutlined />} color="#faad14">
              {t('app.skip')}
            </Tag>
          )}
        </>
      )
    }
  ];

  return (
    <ProTable<IdentitySourceEventRecordListResult>
      params={{ identitySourceId }}
      columns={columns}
      className={styles.main}
      rowKey="id"
      search={{ filterType: 'light' }}
      scroll={{ x: 900 }}
      pagination={{ defaultPageSize: 10, showQuickJumper: false }}
      request={async (params) => {
        const { list, total } = await getIdentitySourceEventRecordList({
          identitySourceId,
          current: params.current,
          pageSize: params.pageSize,
          actionType: params.actionType,
          objectType: params.objectType,
          status: params.status
        });
        return { data: list, success: true, total };
      }}
      toolBarRender={() => []}
    />
  );
};

export default EventRecord;
