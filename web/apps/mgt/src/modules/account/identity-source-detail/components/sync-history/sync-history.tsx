import { useTranslation } from '@brainid/site-i18n/react';
import type { IdentitySourceSyncHistoryListResult } from '@brainid/api-client';
import { CloudSyncOutlined, SyncOutlined } from '@ant-design/icons';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { Alert, App, Button, Space, Tag } from 'antd';
import { useAdministratorPermission } from '@/components/administrator-permission';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';
import { createStyles } from 'antd-style';

import { executeIdentitySourceSync, getIdentitySourceSyncHistoryList } from '../../service';
import SyncRecord from '../sync-record';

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

export interface SyncHistoryProps {
  identitySourceId: string;
}

export const SyncHistory = ({ identitySourceId }: SyncHistoryProps): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const reloadTimerRef = useRef<number | undefined>(undefined);
  const [recordOpen, setRecordOpen] = useState(false);
  const [syncHistoryId, setSyncHistoryId] = useState<string>();
  const [objectType, setObjectType] = useState<string>();
  const { styles } = useStyle();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:identity_source:manage');

  useEffect(
    () => () => {
      if (reloadTimerRef.current) {
        window.clearInterval(reloadTimerRef.current);
      }
    },
    []
  );

  const columns: ProColumns<IdentitySourceSyncHistoryListResult>[] = [
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.batch'),
      fixed: 'left',
      width: 100,
      dataIndex: 'batch',
      align: 'center',
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.trigger_type'),
      dataIndex: 'triggerType',
      ellipsis: true,
      filterSearch: true,
      align: 'center',
      valueType: 'select',
      valueEnum: {
        manual: {
          text: t(
            'pages.account.identity_source_detail.sync_history.columns.value_enum.value_enum.manual'
          )
        },
        job: {
          text: t(
            'pages.account.identity_source_detail.sync_history.columns.value_enum.value_enum.job'
          )
        }
      }
    },
    {
      title: t('pages.account.identity_source_detail.common.object_type'),
      dataIndex: 'objectType',
      align: 'center',
      valueType: 'select',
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
      title: t('pages.account.identity_source_detail.sync_history.columns.created_count'),
      dataIndex: 'createdCount',
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.updated_count'),
      dataIndex: 'updatedCount',
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.deleted_count'),
      dataIndex: 'deletedCount',
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.skipped_count'),
      dataIndex: 'skippedCount',
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.start_time'),
      dataIndex: 'startTime',
      ellipsis: true,
      search: false,
      align: 'center',
      valueType: 'dateTime'
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.end_time'),
      dataIndex: 'endTime',
      ellipsis: true,
      search: false,
      align: 'center',
      valueType: 'dateTime'
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.spend_time'),
      dataIndex: 'spendTime',
      valueType: 'second',
      search: false
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.status'),
      dataIndex: 'status',
      filterSearch: true,
      valueType: 'select',
      width: 100,
      valueEnum: {
        success: { text: t('app.success') },
        fail: { text: t('app.fail') },
        pending: {
          text: t(
            'pages.account.identity_source_detail.sync_history.columns.status.pending'
          )
        }
      },
      renderText: (text) => (
        <Space>
          {text === 'success' && <Tag color="#87d068">{t('app.success')}</Tag>}
          {text === 'fail' && <Tag color="#e54545">{t('app.fail')}</Tag>}
          {text === 'pending' && (
            <Tag icon={<SyncOutlined spin />} color="#1677ff">
              {t('pages.account.identity_source_detail.sync_history.columns.status.pending')}
            </Tag>
          )}
        </Space>
      )
    },
    {
      title: t('pages.account.identity_source_detail.sync_history.columns.option'),
      align: 'center',
      valueType: 'option',
      width: 100,
      fixed: 'right',
      render: (_, row) => [
        <a
          key="details"
          onClick={() => {
            setSyncHistoryId(row.id);
            setRecordOpen(true);
            setObjectType(row.objectType);
          }}
         href="#" onClickCapture={(event) => event.preventDefault()}>
          {t('app.detail')}
        </a>
      ]
    }
  ];

  return (
    <>
      <ProTable<IdentitySourceSyncHistoryListResult>
        actionRef={actionRef}
        columns={columns}
        className={styles.main}
        params={{ identitySourceId }}
        request={async (params) => {
          const { list, total } = await getIdentitySourceSyncHistoryList({
            identitySourceId,
            current: params.current,
            pageSize: params.pageSize,
            objectType: params.objectType,
            triggerType: params.triggerType,
            status: params.status
          });
          if (
            reloadTimerRef.current &&
            !list.some((item) => item.status === 'pending')
          ) {
            window.clearInterval(reloadTimerRef.current);
            reloadTimerRef.current = undefined;
          }
          return { data: list, success: true, total };
        }}
        rowKey="id"
        pagination={{ defaultPageSize: 10, showQuickJumper: true }}
        scroll={{ x: 1300 }}
        search={{ filterType: 'light' }}
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  icon={<CloudSyncOutlined />}
                  type="primary"
                  key="pull"
                  onClick={() => {
              modal.info({
                title: t(
                  'pages.account.identity_source_detail.sync_history.tool_bar_render.title'
                ),
                width: 500,
                onOk: async () => {
                  const { success } = await executeIdentitySourceSync(identitySourceId);
                  if (success) {
                    message.success(
                      t(
                        'pages.account.identity_source_detail.sync_history.tool_bar_render.success.title'
                      )
                    );
                    if (reloadTimerRef.current) {
                      window.clearInterval(reloadTimerRef.current);
                    }
                    reloadTimerRef.current = window.setInterval(() => {
                      actionRef.current?.reload();
                    }, 5000);
                  }
                },
                content: (
                  <Space direction="vertical">
                    <span>
                      {t(
                        'pages.account.identity_source_detail.sync_history.tool_bar_render.content.title'
                      )}
                    </span>
                    <Alert
                      type="info"
                      banner
                      showIcon={false}
                      description={t(
                        'pages.account.identity_source_detail.sync_history.tool_bar_render.content.description'
                      )}
                    />
                  </Space>
                ),
                okText: t('app.confirm'),
                okType: 'primary',
                centered: false,
                maskClosable: false,
                okCancel: true
              });
            }}
          >
                  {t('pages.account.identity_source_detail.sync_history.tool_bar_render.title')}
                </Button>
              ]
            : []
        }
      />
      {syncHistoryId && objectType && (
        <SyncRecord
          open={recordOpen}
          syncHistoryId={syncHistoryId}
          objectType={objectType}
          onClose={() => {
            setRecordOpen(false);
          }}
        />
      )}
    </>
  );
};

export default SyncHistory;
