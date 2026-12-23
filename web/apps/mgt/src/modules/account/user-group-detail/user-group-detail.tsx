import { history } from '@@/core/history';
import { ExclamationCircleFilled } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import type { UserGroupResult } from '@brainid/api-client';
import { ProDescriptions } from '@ant-design/pro-components';
import type { ProDescriptionsColumn } from '@ant-design/pro-components';
import { App, Button, Skeleton } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import AccessStrategy from './components/access-strategy';
import MemberList from './components/member-list';
import { UserGroupDetailTabs } from './constant';
import { getUserGroup, removeUserGroup, updateUserGroup } from '../user-list/requests';
import useStyles from './style';
import { getPageQuery } from '@/utils';

function buildDetailSearch(type: string, id: string): string {
  const params = new URLSearchParams({ type, id });
  return `?${params.toString()}`;
}

export const UserGroupDetail = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { message, modal } = App.useApp();
  const [detail, setDetail] = useState<UserGroupResult>();
  const [tabActiveKey, setTabActiveKey] = useState<string>();
  const [loading, setLoading] = useState(false);
  const [id, setId] = useState('');

  const goUserGroupList = (): void => {
    history.push('/account/user-group');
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
    // The page initializes its tab once from the current URL.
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
  }, [id]);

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
      editable={{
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
      }}
      dataSource={detail}
      columns={descriptionColumns}
    />
  );

  return (
    <PageContainer
      onBack={() => {
        goUserGroupList();
      }}
      title={
        loading ? <Skeleton.Input style={{ width: 50 }} active size="small" /> : detail?.name
      }
      content={<>{description}</>}
      tabList={[
        {
          key: UserGroupDetailTabs.member,
          tab: t('pages.account.user_group_detail.tab_list.member')
        },
        {
          key: UserGroupDetailTabs.app_access,
          tab: t('pages.account.user_group_detail.tab_list.app_access')
        }
      ]}
      extra={[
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
      ]}
      tabActiveKey={tabActiveKey}
      onTabChange={(key: string) => {
        setTabActiveKey(key);
        window.history.replaceState(null, '', buildDetailSearch(key, id));
      }}
    >
      {UserGroupDetailTabs.member === tabActiveKey && <MemberList id={id} />}
      {UserGroupDetailTabs.app_access === tabActiveKey && <AccessStrategy userGroupId={id} />}
    </PageContainer>
  );
};

export default UserGroupDetail;
