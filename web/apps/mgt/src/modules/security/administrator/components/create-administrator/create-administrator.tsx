import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormSelect } from '@ant-design/pro-components';
import { Form } from 'antd';
import { useCallback, useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import type { AdministratorCreateValues } from '../../data';
import { searchCandidateUsers } from '../../service';
import { useStyles } from '../../style';

interface CreateAdministratorFormValues {
  userId?: string;
}

interface UserOption {
  label: string;
  value: string;
}

export interface CreateAdministratorProps {
  open: boolean;
  onCancel: () => void;
  onFinish: (values: AdministratorCreateValues) => Promise<boolean | void>;
}

export const CreateAdministrator = ({
  open,
  onCancel,
  onFinish
}: CreateAdministratorProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<CreateAdministratorFormValues>();
  const [options, setOptions] = useState<UserOption[]>([]);
  const [fetching, setFetching] = useState(false);
  const debounceRef = useRef<ReturnType<typeof setTimeout>>(undefined);
  const { styles } = useStyles();

  const loadUsers = useCallback(async (keyword?: string): Promise<void> => {
    setFetching(true);
    try {
      setOptions(await searchCandidateUsers(keyword));
    } finally {
      setFetching(false);
    }
  }, []);

  useEffect(() => {
    if (open) {
      setOptions([]);
      void loadUsers();
    }
    return () => {
      if (debounceRef.current) {
        clearTimeout(debounceRef.current);
      }
    };
  }, [open, loadUsers]);

  const handleSearch = (value: string): void => {
    if (debounceRef.current) {
      clearTimeout(debounceRef.current);
    }
    debounceRef.current = setTimeout(() => void loadUsers(value), 300);
  };

  return (
    <ModalForm<CreateAdministratorFormValues>
      open={open}
      title={t('pages.setting.administrator.add_administrator')}
      width="520px"
      layout="horizontal"
      labelAlign="right"
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      className={styles.main}
      form={form}
      autoFocusFirstInput
      modalProps={{
        maskClosable: true,
        destroyOnHidden: true,
        onCancel
      }}
      onFinish={async (values) => {
        if (!values.userId) {
          return false;
        }
        const result = await onFinish({ userId: values.userId });
        return Boolean(result);
      }}
    >
      <ProFormSelect
        name="userId"
        label={t('pages.setting.administrator.modal.from.user')}
        placeholder={t('pages.setting.administrator.modal.from.user.placeholder')}
        options={options}
        rules={[
          {
            required: true,
            message: t('pages.setting.administrator.modal.from.user.rule.0.message')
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

export default CreateAdministrator;
