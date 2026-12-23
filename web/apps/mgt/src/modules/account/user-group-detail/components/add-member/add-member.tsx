import { useTranslation } from '@brainid/site-i18n/react';
import { UserAvatar } from '@brainid/site-ui';
import type { UserListResult } from '@brainid/api-client';
import { DrawerForm, ProTable } from '@ant-design/pro-components';
import type { ProColumns } from '@ant-design/pro-components';
import { Alert, App, Space, Table, Tooltip } from 'antd';
import { useState } from 'react';
import type { Key, ReactElement } from 'react';

import { getUserListNotInGroup } from '../../../user-list/requests';
import useStyle from './style';

const prefixCls = 'user-group-add-member';

export interface AddMemberProps {
  groupId: string;
  visible: boolean;
  onCancel: () => void;
  onFinish: (userIds: Key[]) => Promise<boolean>;
}

export const AddMember = ({
  groupId,
  onFinish,
  onCancel,
  visible,
}: AddMemberProps): ReactElement => {
  const t = useTranslation();
  const [targetKeys, setTargetKeys] = useState<Key[]>([]);
  const { message } = App.useApp();
  const { styles } = useStyle();

  const columns: ProColumns<UserListResult>[] = [
    {
      dataIndex: 'username',
      title: t('pages.account.user_group_detail.common.username'),
      width: 130,
      fixed: 'left',
      filterSearch: true,
      ellipsis: true,
      render: (_dom, record) => (
        <Space>
          <UserAvatar avatar={record.avatar} username={record.username ?? ''} />
          <Tooltip title={record.username}>
            <span>{record?.username}</span>
          </Tooltip>
        </Space>
      ),
    },
    {
      title: t('pages.account.user_group_detail.add_member.columns.full_name'),
      dataIndex: 'fullName',
      align: 'center',
      ellipsis: true,
    },
    {
      title: t('pages.account.user_group_detail.common.phone'),
      dataIndex: 'phone',
      align: 'center',
      ellipsis: true,
    },
    {
      title: t('pages.account.user_group_detail.common.org_display_path'),
      dataIndex: 'orgDisplayPath',
      ellipsis: true,
    },
  ];

  return (
    <DrawerForm
      open={visible}
      preserve={false}
      title={t('pages.account.user_group_detail.add_member.drawer_form.title')}
      width={650}
      drawerProps={{
        destroyOnHidden: true,
        maskClosable: true,
        onClose: () => {
          setTargetKeys([]);
          onCancel();
        },
      }}
      onFinish={async () => {
        if (targetKeys.length > 0) {
          const result = await onFinish(targetKeys);
          if (result) {
            setTargetKeys([]);
          }
          return result;
        }
        message.warning(
          t(
            'pages.account.user_group_detail.add_member.drawer_form.on_finish.message',
          ),
        );
        return false;
      }}
    >
      <div className={styles.main}>
        <div className={prefixCls}>
          <Alert
            banner
            type="info"
            message={t(
              'pages.account.user_group_detail.add_member.alert.message',
            )}
          />
          <ProTable<UserListResult>
            className={`${prefixCls}-table`}
            cardProps={{ variant: 'borderless', style: { boxShadow: 'none' } }}
            rowSelection={{
              selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT],
              selectedRowKeys: targetKeys,
              onChange: (selectedRowKeys) => {
                setTargetKeys(selectedRowKeys);
              },
            }}
            scroll={{ x: 600 }}
            search={false}
            options={{
              setting: true,
              density: false,
              search: {
                placeholder: t(
                  'pages.account.user_group_detail.add_member.pro_table.options.0.search.placeholder',
                ),
                name: 'keyword',
              },
            }}
            params={{ id: groupId }}
            tableAlertRender={false}
            columns={columns}
            rowKey="id"
            pagination={{
              defaultPageSize: 10,
              showQuickJumper: false,
              showPrevNextJumpers: false,
            }}
            request={async (params) => {
              const result = await getUserListNotInGroup({
                id: groupId,
                current: params.current,
                pageSize: params.pageSize,
                keyword: params.keyword as string | undefined,
              });
              return {
                data: result.list ?? [],
                success: true,
                total: result.pagination?.total ?? 0,
              };
            }}
          />
        </div>
      </div>
    </DrawerForm>
  );
};

export default AddMember;
