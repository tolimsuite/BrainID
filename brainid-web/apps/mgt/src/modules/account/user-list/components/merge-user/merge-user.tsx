import { useTranslation } from '@brainid/site-i18n/react';
import type { UserListResult } from '@brainid/api-client';
import { ModalForm, ProFormSelect } from '@ant-design/pro-components';
import { Alert, Form } from 'antd';
import { useCallback, useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import type { MergeTargetOption } from '../../requests';
import { searchMergeTargets } from '../../requests';

interface MergeUserFormValues {
  targetUserId?: string;
}

export interface MergeUserProps {
  open: boolean;
  user?: UserListResult;
  onCancel: () => void;
  onFinish: (targetUserId: string) => Promise<boolean | void>;
}

export const MergeUser = ({
  open,
  user,
  onCancel,
  onFinish
}: MergeUserProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<MergeUserFormValues>();
  const [options, setOptions] = useState<MergeTargetOption[]>([]);
  const [fetching, setFetching] = useState(false);
  const debounceRef = useRef<ReturnType<typeof setTimeout>>(undefined);

  const loadUsers = useCallback(
    async (keyword?: string): Promise<void> => {
      if (!user?.id) {
        setOptions([]);
        return;
      }
      setFetching(true);
      try {
        setOptions(await searchMergeTargets(keyword, user.id));
      } finally {
        setFetching(false);
      }
    },
    [user?.id]
  );

  useEffect(() => {
    if (open) {
      form.resetFields();
      setOptions([]);
      void loadUsers();
    }
    return () => {
      if (debounceRef.current) {
        clearTimeout(debounceRef.current);
      }
    };
  }, [open, loadUsers, form]);

  const handleSearch = (value: string): void => {
    if (debounceRef.current) {
      clearTimeout(debounceRef.current);
    }
    debounceRef.current = setTimeout(() => void loadUsers(value), 300);
  };

  return (
    <ModalForm<MergeUserFormValues>
      open={open}
      title={t('pages.account.user_list.user.merge.title')}
      width="560px"
      layout="horizontal"
      labelAlign="right"
      labelCol={{ span: 5 }}
      wrapperCol={{ span: 19 }}
      form={form}
      modalProps={{
        maskClosable: false,
        destroyOnHidden: true,
        onCancel
      }}
      onFinish={async (values) => {
        if (!values.targetUserId) {
          return false;
        }
        return Boolean(await onFinish(values.targetUserId));
      }}
    >
      <Alert
        type="warning"
        showIcon
        message={t('pages.account.user_list.user.merge.warning')}
        description={t('pages.account.user_list.user.merge.warning_detail')}
        style={{ marginBottom: 16 }}
      />
      <p>
        {t('pages.account.user_list.user.merge.source')}:
        <strong>{user?.username}</strong>
        {user?.fullName ? ` (${user.fullName})` : ''}
      </p>
      <ProFormSelect
        name="targetUserId"
        label={t('pages.account.user_list.user.merge.target')}
        placeholder={t('pages.account.user_list.user.merge.target.placeholder')}
        options={options}
        rules={[
          {
            required: true,
            message: t('pages.account.user_list.user.merge.target.required')
          }
        ]}
        fieldProps={{
          showSearch: true,
          filterOption: false,
          allowClear: true,
          loading: fetching,
          onSearch: handleSearch
        }}
      />
    </ModalForm>
  );
};

export default MergeUser;
