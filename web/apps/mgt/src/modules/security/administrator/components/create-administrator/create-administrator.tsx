import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormSelect } from '@ant-design/pro-components';
import { Form } from 'antd';
import { useCallback, useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import type { AdministratorCreateValues } from '../../data';
import { getAllRoles, searchCandidateUsers } from '../../service';
import { useStyles } from '../../style';

interface CreateAdministratorFormValues {
  userId?: string;
  roleIds?: string[];
}

interface Option {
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
  const [options, setOptions] = useState<Option[]>([]);
  const [roleOptions, setRoleOptions] = useState<Option[]>([]);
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
    if (!open) {
      return undefined;
    }
    setOptions([]);
    setRoleOptions([]);
    void loadUsers();
    let active = true;
    void getAllRoles()
      .then((roles) => {
        if (!active) {
          return;
        }
        setRoleOptions(
          roles
            .filter((role): role is typeof role & { id: string } => Boolean(role.id))
            .map((role) => ({
              value: role.id,
              label: role.name ?? role.code ?? role.id
            }))
        );
      })
      .catch(() => {
        if (active) {
          setRoleOptions([]);
        }
      });
    return () => {
      active = false;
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
        const roleIds = values.roleIds?.length ? values.roleIds : undefined;
        const result = await onFinish({ userId: values.userId, roleIds });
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
      <ProFormSelect
        name="roleIds"
        label={t('pages.setting.administrator.modal.from.roles')}
        placeholder={t('pages.setting.administrator.modal.from.roles.placeholder')}
        extra={t('pages.setting.administrator.modal.from.roles.extra')}
        options={roleOptions}
        fieldProps={{
          mode: 'multiple',
          showSearch: true,
          optionFilterProp: 'label',
          allowClear: true
        }}
      />
    </ModalForm>
  );
};

export default CreateAdministrator;
