import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormSelect } from '@ant-design/pro-components';
import { Form } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { getAllRoles } from '../../service';
import { useStyles } from '../../style';

interface AssignRolesFormValues {
  roleIds?: string[];
}

interface RoleOption {
  label: string;
  value: string;
}

export interface AssignRolesProps {
  open: boolean;
  roleIds?: string[];
  onCancel: () => void;
  onFinish: (roleIds: string[]) => Promise<boolean | void>;
}

export const AssignRoles = ({
  open,
  roleIds,
  onCancel,
  onFinish
}: AssignRolesProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<AssignRolesFormValues>();
  const [roleOptions, setRoleOptions] = useState<RoleOption[]>([]);
  const { styles } = useStyles();

  useEffect(() => {
    if (!open) {
      return undefined;
    }
    form.setFieldsValue({ roleIds: roleIds ?? [] });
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
    };
  }, [form, open, roleIds]);

  return (
    <ModalForm<AssignRolesFormValues>
      open={open}
      title={t('pages.setting.administrator.assign_roles')}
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
        if (!values.roleIds || values.roleIds.length === 0) {
          return false;
        }
        const result = await onFinish(values.roleIds);
        return Boolean(result);
      }}
    >
      <ProFormSelect
        name="roleIds"
        label={t('pages.setting.administrator.modal.from.roles')}
        placeholder={t('pages.setting.administrator.modal.from.roles.placeholder')}
        options={roleOptions}
        rules={[
          {
            required: true,
            message: t('pages.setting.administrator.modal.from.roles.required')
          }
        ]}
        fieldProps={{
          mode: 'multiple',
          showSearch: true,
          optionFilterProp: 'label',
          allowClear: false
        }}
      />
    </ModalForm>
  );
};

export default AssignRoles;
