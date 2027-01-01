import { useTranslation } from '@brainid/site-i18n/react';
import type { AppAccessPolicyResult } from '@brainid/api-client';
import { ProList } from '@ant-design/pro-components';
import type { ActionType } from '@ant-design/pro-components';
import { App, Avatar, Card, Tooltip } from 'antd';
import { useRef } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { getAppAccessPolicyList, removeAppAccessPolicy } from '../../../user-list/requests';
import useStyle from './style';

const prefixCls = 'user-group-app-access-strategy';

export interface AccessStrategyProps {
  userGroupId: string;
}

export const AccessStrategy = ({ userGroupId }: AccessStrategyProps): ReactElement => {
  const t = useTranslation();
  const actionRef = useRef<ActionType>(undefined);
  const { styles } = useStyle();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const canViewApps = hasPermission('app:view');

  return (
    <div className={styles.main}>
      <ProList<AppAccessPolicyResult>
        pagination={{
          defaultPageSize: 10,
          showSizeChanger: false
        }}
        actionRef={actionRef}
        grid={{
          xs: 1,
          sm: 2,
          md: 3,
          lg: 3,
          xl: 4,
          xxl: 5
        }}
        headerTitle={t('pages.account.user_group_detail.access_strategy')}
        request={async (params) => {
          if (!canViewApps) {
            return { data: [], success: true, total: 0 };
          }
          const result = await getAppAccessPolicyList({
            current: params.current,
            pageSize: params.pageSize,
            subjectId: userGroupId,
            subjectType: 'USER_GROUP'
          });
          return {
            data: result.list ?? [],
            success: true,
            total: result.pagination?.total ?? 0
          };
        }}
        rowKey="id"
        itemRender={(row) => (
          <Card hoverable styles={{ body: { padding: 0 } }} style={{ margin: 10 }}>
            <div className={`${prefixCls}-content`} key={row.id}>
              <div className={`${prefixCls}-content-status`} />
              <div className={`${prefixCls}-content-title`}>
                <div className={`${prefixCls}-content-title-avatar`}>
                  <Avatar src={row.appIcon} />
                </div>
                <Tooltip title={row.appName}>
                  <div className={`${prefixCls}-content-title-text`}>{row.appName}</div>
                </Tooltip>
              </div>
              <div className={`${prefixCls}-content-operate`}>
                {canManage && (
                <a
                  key="remove"
                  style={{ color: 'red' }}
                  onClick={() => {
                    const confirmed = modal.error({
                      title: t('pages.account.user_group_detail.access_strategy.remove_title'),
                      content: t('pages.account.user_group_detail.access_strategy.remove_content'),
                      okText: t('app.confirm'),
                      centered: true,
                      okType: 'primary',
                      okCancel: true,
                      cancelText: t('app.cancel'),
                      onOk: async () => {
                        const { success } = await removeAppAccessPolicy(row.id ?? '');
                        if (success) {
                          confirmed.destroy();
                          message.success(t('app.operation_success'));
                          actionRef.current?.reload();
                        }
                      }
                    });
                  }}
                 href="#" onClickCapture={(event) => event.preventDefault()}>
                  {t('pages.account.user_detail.access_strategy.remove')}
                </a>
                )}
              </div>
            </div>
          </Card>
        )}
      />
    </div>
  );
};

export default AccessStrategy;
