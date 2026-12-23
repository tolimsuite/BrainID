import { useTranslation } from '@brainid/site-i18n/react';
import type { IdentitySourceSyncRecordListResult } from '@brainid/api-client';
import {
  CheckCircleOutlined,
  CloseCircleOutlined,
  ExclamationCircleOutlined
} from '@ant-design/icons';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { Drawer, Tag } from 'antd';
import { useRef } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

import { getIdentitySourceSyncRecordList } from '../../service';

export interface SyncRecordProps {
  syncHistoryId: string;
  open: boolean;
  onClose: () => void;
  objectType: string;
}

const useStyle = createStyles(({ prefixCls }) => {
  const antCls = `.${prefixCls}`;
  return {
    main: {
      [`${antCls}-pro-card ${antCls}-pro-card-body`]: {
        padding: '24px 0px 0px'
      }
    }
  };
});

export const SyncRecord = ({
  syncHistoryId,
  open,
  onClose,
  objectType
}: SyncRecordProps): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const { styles } = useStyle();

  const columns: ProColumns<IdentitySourceSyncRecordListResult>[] = [
    {
      title: t('pages.account.identity_source_detail.common.action_type'),
      dataIndex: 'actionType',
      align: 'center',
      width: 80,
      ellipsis: true,
      valueType: 'select',
      valueEnum: {
        insert: { text: t('app.create') },
        update: { text: t('app.update') },
        delete: { text: t('app.delete') }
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
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.common.desc'),
      dataIndex: 'desc',
      ellipsis: true,
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.sync_record.columns.status'),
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
    <Drawer
      open={open}
      title={t('pages.account.identity_source_detail.sync_record.drawer.title')}
      onClose={onClose}
      width={630}
      destroyOnHidden
      styles={{ body: { paddingTop: 0 } }}
    >
      <div className={styles.main}>
        <ProTable<IdentitySourceSyncRecordListResult>
          actionRef={actionRef}
          columns={columns}
          cardProps={{ variant: 'borderless', style: { boxShadow: 'none' } }}
          search={{ filterType: 'light' }}
          params={{ syncHistoryId, objectType }}
          request={async (params) => {
            const { list, total } = await getIdentitySourceSyncRecordList({
              syncHistoryId,
              objectType,
              current: params.current,
              pageSize: params.pageSize,
              actionType: params.actionType,
              status: params.status
            });
            return { data: list, success: true, total };
          }}
          rowKey="id"
          pagination={{ defaultPageSize: 10, showQuickJumper: false }}
        />
      </div>
    </Drawer>
  );
};

export default SyncRecord;
