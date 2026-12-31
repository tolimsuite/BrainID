import { history } from '@@/core/history';
import { ExclamationCircleFilled } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import type { UserGroupResult } from '@brainid/api-client';
import { ProDescriptions } from '@ant-design/pro-components';
import type { ProDescriptionsColumn } from '@ant-design/pro-components';
import { App, Button, Skeleton, Tag } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import AccessStrategy from './components/access-strategy';
import ExceptionList from './components/exception-list';
import MemberList from './components/member-list';
import RuleConfig from './components/rule-config';
import { UserGroupDetailTabs } from './constant';
import {
  REFRESH_POLL_INTERVAL_MS,
  RefreshStatusTag,
  isRefreshPending,
  readApiErrorMessage
} from '../user-group-rule';
import {
  disableUserGroup,
  enableUserGroup,
  getUserGroup,
  refreshUserGroup,
  removeUserGroup,
  updateUserGroup
} from '../user-list/requests';
import useStyles from './style';
import { useAdministratorPermission } from '@/components/administrator-permission';
import { getPageQuery } from '@/utils';

function buildDetailSearch(type: string, id: string): string {
  const params = new URLSearchParams({ type, id });
  return `?${params.toString()}`;
}

export const UserGroupDetail = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:user_group:manage');
  const [detail, setDetail] = useState<UserGroupResult>();
  const [tabActiveKey, setTabActiveKey] = useState<string>();
  const [loading, setLoading] = useState(false);
  const [id, setId] = useState('');
  const [detailVersion, setDetailVersion] = useState(0);
  const [memberVersion, setMemberVersion] = useState(0);
  const [refreshing, setRefreshing] = useState(false);
  const [toggling, setToggling] = useState(false);
  const previousRefreshStatus = useRef<string | undefined>(undefined);

  const goUserGroupList = (): void => {
    history.push('/account/user-group');
  };

  const reloadDetail = (): void => {
    setDetailVersion((version) => version + 1);
  };

  useEffect(() => {
    const query = getPageQuery();
    const groupId = query.id ?? '';
    const type = query.type;
    if (!groupId) {
      void message.warning(t('pages.account.user_group_detail.use_mount.message'));
      goUserGroupList();
      return;
    }
    setId(groupId);
    if (!type || !(type in UserGroupDetailTabs)) {
      setTabActiveKey(UserGroupDetailTabs.member);
      window.history.replaceState(null, '', buildDetailSearch(UserGroupDetailTabs.member, groupId));
      return;
    }
    setTabActiveKey(type);

  }, []);

  useEffect(() => {
    if (!id) {
      return;
    }
    let active = true;
    setLoading(true);
    void getUserGroup(id)
      .then((result) => {
        if (active && result) {
          setDetail(result);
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
  }, [id, detailVersion]);

  const isDynamic = detail?.groupType === 'dynamic';
  const enabled = detail?.enabled !== false;
  const refreshPending = isRefreshPending(detail?.refreshStatus);

  useEffect(() => {
    if (
      !detail ||
      detail.groupType === 'dynamic' ||
      (tabActiveKey !== UserGroupDetailTabs.rule && tabActiveKey !== UserGroupDetailTabs.exception)
    ) {
      return;
    }
    setTabActiveKey(UserGroupDetailTabs.member);
    window.history.replaceState(
      null,
      '',
      buildDetailSearch(UserGroupDetailTabs.member, detail.id ?? id)
    );
  }, [detail, tabActiveKey, id]);

  useEffect(() => {
    if (!id || !refreshPending) {
      return;
    }
    let active = true;
    const timer = window.setInterval(() => {
      void getUserGroup(id)
        .then((result) => {
          if (active && result) {
            setDetail(result);
          }
        })
        .catch(() => undefined);
    }, REFRESH_POLL_INTERVAL_MS);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [id, refreshPending]);

  useEffect(() => {
    const previous = previousRefreshStatus.current;
    previousRefreshStatus.current = detail?.refreshStatus;
    if (!previous || !isRefreshPending(previous) || isRefreshPending(detail?.refreshStatus)) {
      return;
    }
    setMemberVersion((version) => version + 1);
  }, [detail?.refreshStatus]);

  const handleRefresh = async (): Promise<void> => {
    setRefreshing(true);
    try {
      const response = await refreshUserGroup(id);
      if (response.success) {
        message.success(t('pages.account.user_group_detail.extra.refresh_success'));
        const nextStatus = response.result?.refreshStatus;
        if (nextStatus) {
          setDetail((current) => (current ? { ...current, refreshStatus: nextStatus } : current));
        }
        reloadDetail();
      } else {
        message.error(response.message ?? t('app.operation_failed'));
      }
    } catch (reason) {
      message.error(readApiErrorMessage(reason) ?? t('app.operation_failed'));
    } finally {
      setRefreshing(false);
    }
  };

  const handleToggleEnabled = (): void => {
    const nextEnabled = !enabled;
    modal.confirm({
      centered: true,
      title: t(
        nextEnabled
          ? 'pages.account.user_group_detail.extra.enable_confirm_title'
          : 'pages.account.user_group_detail.extra.disable_confirm_title'
      ),
      content: t(
        nextEnabled
          ? 'pages.account.user_group_detail.extra.enable_confirm_content'
          : 'pages.account.user_group_detail.extra.disable_confirm_content'
      ),
      okText: t('app.confirm'),
      cancelText: t('app.cancel'),
      onOk: async () => {
        setToggling(true);
        try {
          const response = nextEnabled
            ? await enableUserGroup(id)
            : await disableUserGroup(id);
          if (response.success) {
            message.success(t('app.operation_success'));
            reloadDetail();
            setMemberVersion((version) => version + 1);
          } else {
            message.error(response.message ?? t('app.operation_failed'));
          }
        } catch (reason) {
          message.error(readApiErrorMessage(reason) ?? t('app.operation_failed'));
        } finally {
          setToggling(false);
        }
      }
    });
  };

  const descriptionColumns: ProDescriptionsColumn<UserGroupResult>[] = [
    {
      key: 'name',
      title: t('pages.account.user_group_detail.descriptions.name'),
      dataIndex: 'name',
      fieldProps: { maxLength: 8 }
    },
    {
      key: 'remark',
      title: t('pages.account.user_group_detail.descriptions.remark'),
      className: styles.descriptionRemark,
      dataIndex: 'remark',
      valueType: 'textarea',
      fieldProps: { rows: 2, maxLength: 20 }
    },
    {
      key: 'code',
      title: t('pages.account.user_group_detail.descriptions.code'),
      dataIndex: 'code',
      copyable: true,
      editable: false
    },
    {
      key: 'groupType',
      title: t('pages.account.user_group.group_type'),
      dataIndex: 'groupType',
      editable: false,
      render: (_, record) => (
        <Tag color={record.groupType === 'dynamic' ? 'blue' : 'default'}>
          {record.groupType === 'dynamic'
            ? t('pages.account.user_group.group_type.dynamic')
            : t('pages.account.user_group.group_type.static')}
        </Tag>
      )
    },
    {
      key: 'memberCount',
      title: t('pages.account.user_group.member_count'),
      dataIndex: 'memberCount',
      editable: false
    },
    {
      key: 'enabled',
      title: t('pages.account.user_group.enabled'),
      dataIndex: 'enabled',
      editable: false,
      render: (_, record) => (
        <Tag color={record.enabled !== false ? 'success' : 'default'}>
          {record.enabled !== false
            ? t('pages.account.user_group.enabled.true')
            : t('pages.account.user_group.enabled.false')}
        </Tag>
      )
    },
    {
      key: 'refreshStatus',
      title: t('pages.account.user_group.refresh_status'),
      dataIndex: 'refreshStatus',
      editable: false,
      render: (_, record) => (
        <RefreshStatusTag
          status={record.refreshStatus}
          lastRefreshTime={record.lastRefreshTime}
          error={record.refreshError}
        />
      )
    },
    {
      key: 'createTime',
      title: t('pages.account.user_group_detail.descriptions.create_time'),
      dataIndex: 'createTime',
      valueType: 'dateTime',
      editable: false
    }
  ];

  const description = loading ? (
    <Skeleton active paragraph={{ rows: 1 }} />
  ) : (
    <ProDescriptions<UserGroupResult>
      size="small"
      column={2}
      editable={
        canManage
          ? {
              onSave: async (_key, record) => {
                try {
                  const { success } = await updateUserGroup({
                    id: record.id as string,
                    name: record.name as string,
                    code: record.code as string,
                    remark: record.remark
                  });
                  if (success) {
                    message.success(t('app.operation_success'));
                    setDetail(record);
                    return true;
                  }
                } catch {
                  message.error(t('app.operation_failed'));
                }
                return false;
              }
            }
          : undefined
      }
      dataSource={detail}
      columns={descriptionColumns}
    />
  );

  const tabList = [
    {
      key: UserGroupDetailTabs.member,
      tab: t('pages.account.user_group_detail.tab_list.member')
    },
    ...(isDynamic
      ? [
          {
            key: UserGroupDetailTabs.rule,
            tab: t('pages.account.user_group_detail.tab_list.rule')
          },
          {
            key: UserGroupDetailTabs.exception,
            tab: t('pages.account.user_group_detail.tab_list.exception')
          }
        ]
      : []),
    {
      key: UserGroupDetailTabs.app_access,
      tab: t('pages.account.user_group_detail.tab_list.app_access')
    }
  ];

  return (
    <PageContainer
      onBack={() => {
        goUserGroupList();
      }}
      title={
        loading ? <Skeleton.Input style={{ width: 50 }} active size="small" /> : detail?.name
      }
      content={<>{description}</>}
      tabList={tabList}
      extra={
        canManage
          ? [
              ...(isDynamic
                ? [
                    <Button
                      key="refresh"
                      loading={refreshing}
                      disabled={refreshPending}
                      onClick={() => void handleRefresh()}
                    >
                      {refreshPending
                        ? t('pages.account.user_group.refresh_status.computing')
                        : t('pages.account.user_group_detail.extra.refresh')}
                    </Button>,
                    <Button
                      key="toggle"
                      loading={toggling}
                      type={enabled ? 'default' : 'primary'}
                      onClick={handleToggleEnabled}
                    >
                      {enabled
                        ? t('pages.account.user_group_detail.extra.disable')
                        : t('pages.account.user_group_detail.extra.enable')}
                    </Button>
                  ]
                : []),
              <Button
                key="delete"
                type="primary"
                danger
                onClick={() => {
                  const confirmed = modal.error({
                    centered: true,
                    title: t('pages.account.user_group_detail.extra.delete.confirm_title'),
                    icon: <ExclamationCircleFilled />,
                    content: t('pages.account.user_group_detail.extra.delete.confirm_content'),
                    okText: t('app.confirm'),
                    okType: 'danger',
                    okCancel: true,
                    cancelText: t('app.cancel'),
                    onOk: async () => {
                      try {
                        const { success } = await removeUserGroup(id);
                        if (success) {
                          message.success(t('app.operation_success'));
                          confirmed.destroy();
                          goUserGroupList();
                        }
                      } catch {
                        message.error(t('app.operation_failed'));
                      }
                    }
                  });
                }}
              >
                {t('pages.account.user_group_detail.extra.delete')}
              </Button>
            ]
          : []
      }
      tabActiveKey={tabActiveKey}
      onTabChange={(key: string) => {
        setTabActiveKey(key);
        window.history.replaceState(null, '', buildDetailSearch(key, id));
      }}
    >
      <PageTransition transitionKey={tabActiveKey ?? 'loading'}>
        {UserGroupDetailTabs.member === tabActiveKey && (
          <MemberList
            id={id}
            readOnly={isDynamic}
            canManage={canManage}
            refreshKey={memberVersion}
          />
        )}
        {UserGroupDetailTabs.rule === tabActiveKey && isDynamic && detail && (
          <RuleConfig
            detail={detail}
            canManage={canManage}
            onSaved={() => {
              reloadDetail();
            }}
          />
        )}
        {UserGroupDetailTabs.exception === tabActiveKey && isDynamic && (
          <ExceptionList userGroupId={id} canManage={canManage} onChanged={reloadDetail} />
        )}
        {UserGroupDetailTabs.app_access === tabActiveKey && <AccessStrategy userGroupId={id} />}
      </PageTransition>
    </PageContainer>
  );
};

export default UserGroupDetail;
