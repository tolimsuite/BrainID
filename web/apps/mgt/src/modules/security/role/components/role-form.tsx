import type { AdminPermissionGroupResult, AdminRoleResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { FooterToolbar, ProCard } from '@ant-design/pro-components';
import { App, Button, Form, Input, Spin, Tree } from 'antd';
import { useEffect, useState } from 'react';
import type { Key, ReactElement } from 'react';

import type { RoleFormValues } from '../data';
import { createRole, getPermissionList, updateRole } from '../service';
import useStyles from '../style';

const ROLE_FORM_LAYOUT = {
  labelCol: {
    xs: { span: 24 },
    sm: { span: 7 },
    md: { span: 6 },
    xl: { span: 5 }
  },
  wrapperCol: {
    xs: { span: 24 },
    sm: { span: 17 },
    md: { span: 18 },
    xl: { span: 19 }
  }
};

export interface RoleFormProps {
  role?: AdminRoleResult;
  onCancel: () => void;
  onSaved: () => void;
}

export const RoleForm = ({ role, onCancel, onSaved }: RoleFormProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const { styles } = useStyles();
  const [form] = Form.useForm<RoleFormValues>();
  const [groups, setGroups] = useState<AdminPermissionGroupResult[]>([]);
  const [permissionCodes, setPermissionCodes] = useState<string[]>(role?.permissions ?? []);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const isEdit = Boolean(role?.id);
  const treeData = groups.map((group, index) => ({
    key: `group:${index}`,
    title: group.group,
    children: group.permissions.map((permission) => ({
      key: permission.code,
      title: permission.name
    }))
  }));

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getPermissionList()
      .then((result) => {
        if (active) {
          setGroups(result);
        }
      })
      .catch(() => {
        if (active) {
          message.error(t('pages.security.role.form.load_failed'));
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
  }, [message, t]);

  const handlePermissionCheck = (
    checked: Key[] | { checked: Key[]; halfChecked: Key[] }
  ): void => {
    const keys = Array.isArray(checked) ? checked : checked.checked;
    const validCodes = new Set(
      groups.flatMap((group) => group.permissions.map((permission) => permission.code))
    );
    setPermissionCodes(keys.map(String).filter((code) => validCodes.has(code)));
  };

  const handleFinish = async (values: RoleFormValues): Promise<void> => {
    setSaving(true);
    try {
      if (role?.id) {
        const { success } = await updateRole(role.id, {
          name: (values.name ?? '').trim(),
          description: values.description?.trim() || undefined,
          permissionCodes
        });
        if (!success) {
          message.error(t('pages.security.role.form.save_failed'));
          return;
        }
      } else {
        const { success } = await createRole({
          name: (values.name ?? '').trim(),
          code: (values.code ?? '').trim(),
          description: values.description?.trim() || undefined,
          permissionCodes
        });
        if (!success) {
          message.error(t('pages.security.role.form.save_failed'));
          return;
        }
      }
      message.success(t('pages.security.role.form.save_success'));
      onSaved();
    } catch {
      message.error(t('pages.security.role.form.save_failed'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <ProCard
      title={
        isEdit
          ? t('pages.security.role.title.edit')
          : t('pages.security.role.title.create')
      }
      extra={<Button onClick={onCancel}>{t('pages.security.role.back')}</Button>}
    >
      <Spin spinning={loading || saving}>
        <Form<RoleFormValues>
          form={form}
          layout="horizontal"
          labelAlign="left"
          requiredMark={false}
          {...ROLE_FORM_LAYOUT}
          initialValues={{
            name: role?.name,
            code: role?.code,
            description: role?.description
          }}
          onFinish={(values) => void handleFinish(values)}
        >
          <Form.Item
            label={t('pages.security.role.form.name')}
            name="name"
            rules={[
              {
                required: true,
                whitespace: true,
                message: t('pages.security.role.form.name.required')
              },
              {
                max: 128,
                message: t('pages.security.role.form.name.too_long')
              }
            ]}
          >
            <Input
              placeholder={t('pages.security.role.form.name.placeholder')}
              autoComplete="off"
            />
          </Form.Item>
          {isEdit ? (
            <Form.Item label={t('pages.security.role.form.code')} name="code">
              <Input disabled />
            </Form.Item>
          ) : (
            <Form.Item
              label={t('pages.security.role.form.code')}
              name="code"
              extra={t('pages.security.role.form.code.extra')}
              rules={[
                {
                  required: true,
                  message: t('pages.security.role.form.code.required')
                },
                {
                  max: 64,
                  message: t('pages.security.role.form.code.too_long')
                },
                {
                  pattern: /^[a-z][a-z0-9_]*$/,
                  message: t('pages.security.role.form.code.invalid')
                }
              ]}
            >
              <Input
                placeholder={t('pages.security.role.form.code.placeholder')}
                autoComplete="off"
              />
            </Form.Item>
          )}
          <Form.Item
            label={t('pages.security.role.form.description')}
            name="description"
          >
            <Input.TextArea
              rows={2}
              placeholder={t('pages.security.role.form.description.placeholder')}
            />
          </Form.Item>
          <Form.Item label={t('pages.security.role.form.permissions')}>
            <Tree
              key={groups.length > 0 ? 'loaded' : 'empty'}
              className={styles.permissionTree}
              checkable
              selectable={false}
              defaultExpandAll
              treeData={treeData}
              checkedKeys={permissionCodes}
              onCheck={handlePermissionCheck}
            />
          </Form.Item>
          <FooterToolbar>
            <Button onClick={onCancel}>{t('pages.security.role.form.cancel')}</Button>
            <Button type="primary" loading={saving} onClick={() => form.submit()}>
              {t('pages.security.role.form.submit')}
            </Button>
          </FooterToolbar>
        </Form>
      </Spin>
    </ProCard>
  );
};

export default RoleForm;
