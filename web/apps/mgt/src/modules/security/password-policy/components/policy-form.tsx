import { PlusOutlined } from '@ant-design/icons';
import type { PasswordPolicyResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserSelect } from '@brainid/site-ui';
import { FooterToolbar, ProCard } from '@ant-design/pro-components';
import { App, Button, Form, Input, InputNumber, Radio, Spin } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import PasswordPolicyFields from './password-policy-fields';
import SubjectRow from './subject-row';
import type { PasswordPolicyFormValues } from '../data';
import {
  INITIAL_PASSWORD_POLICY_FORM_VALUES,
  toPasswordPolicyFormValues,
  toPasswordPolicyUpsertParam
} from '../data';
import {
  createPasswordPolicy,
  fetchPolicyUsersByIds,
  searchPolicyUsers,
  updatePasswordPolicy
} from '../service';
import useStyles from '../style';

const POLICY_FORM_LAYOUT = {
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

export interface PolicyFormProps {
  policy?: PasswordPolicyResult;
  onCancel: () => void;
  onSaved: () => void;
}

export const PolicyForm = ({ policy, onCancel, onSaved }: PolicyFormProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const { styles } = useStyles();
  const [form] = Form.useForm<PasswordPolicyFormValues>();
  const [saving, setSaving] = useState(false);
  const userScope = Form.useWatch('userScope', form);

  const initialValues = policy
    ? toPasswordPolicyFormValues(policy)
    : { ...INITIAL_PASSWORD_POLICY_FORM_VALUES };

  const handleFinish = async (values: PasswordPolicyFormValues): Promise<void> => {
    if (
      values.userScope === 'CUSTOM' &&
      !(values.subjects ?? []).some((subject) => (subject.subjectIds ?? []).length > 0)
    ) {
      message.error(t('pages.setting.security.password_policy.form.custom_scope.required'));
      return;
    }
    setSaving(true);
    try {
      const param = toPasswordPolicyUpsertParam(values);
      if (policy?.id) {
        const { success } = await updatePasswordPolicy(policy.id, param);
        if (!success) {
          message.error(t('pages.setting.security.password_policy.form.save_failed'));
          return;
        }
      } else {
        const { success } = await createPasswordPolicy(param);
        if (!success) {
          message.error(t('pages.setting.security.password_policy.form.save_failed'));
          return;
        }
      }
      message.success(t('pages.setting.security.password_policy.form.save_success'));
      onSaved();
    } catch {
      message.error(t('pages.setting.security.password_policy.form.save_failed'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <ProCard
      title={
        policy
          ? t('pages.setting.security.password_policy.form.title.edit')
          : t('pages.setting.security.password_policy.form.title.create')
      }
      extra={<Button onClick={onCancel}>{t('pages.setting.security.password_policy.form.back')}</Button>}
    >
      <Spin spinning={saving}>
        <Form<PasswordPolicyFormValues>
          form={form}
          layout="horizontal"
          labelAlign="left"
          requiredMark={false}
          {...POLICY_FORM_LAYOUT}
          initialValues={initialValues}
          onFinish={(values) => void handleFinish(values)}
        >
          <Form.Item
            label={t('pages.setting.security.password_policy.form.name')}
            name="name"
            rules={[
              {
                required: true,
                whitespace: true,
                message: t('pages.setting.security.password_policy.form.name.required')
              },
              {
                max: 128,
                message: t('pages.setting.security.password_policy.form.name.too_long')
              }
            ]}
          >
            <Input
              placeholder={t('pages.setting.security.password_policy.form.name.placeholder')}
              autoComplete="off"
            />
          </Form.Item>
          <Form.Item
            label={t('pages.setting.security.password_policy.form.description')}
            name="description"
          >
            <Input.TextArea
              rows={2}
              placeholder={t(
                'pages.setting.security.password_policy.form.description.placeholder'
              )}
            />
          </Form.Item>
          <Form.Item
            label={t('pages.setting.security.password_policy.form.priority')}
            name="priority"
            tooltip={t('pages.setting.security.password_policy.form.priority.tooltip')}
            rules={[
              {
                required: true,
                message: t('pages.setting.security.password_policy.form.priority.required')
              }
            ]}
          >
            <InputNumber min={0} max={10000} precision={0} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item
            label={t('pages.setting.security.password_policy.form.user_scope')}
            required
            extra={t('pages.setting.security.password_policy.form.user_scope.help')}
          >
            <Form.Item
              name="userScope"
              style={{ marginBottom: 0 }}
              rules={[
                {
                  required: true,
                  message: t(
                    'pages.setting.security.password_policy.form.user_scope.required'
                  )
                }
              ]}
            >
              <Radio.Group
                options={[
                  {
                    value: 'ALL_USERS',
                    label: t(
                      'pages.setting.security.password_policy.form.user_scope.all_users'
                    )
                  },
                  {
                    value: 'CUSTOM',
                    label: t('pages.setting.security.password_policy.form.user_scope.custom')
                  }
                ]}
              />
            </Form.Item>
            {userScope === 'CUSTOM' && (
              <div className={styles.softPanel}>
                <Form.List name="subjects">
                  {(fields, { add, remove }) => (
                    <>
                      {fields.map((field) => (
                        <SubjectRow
                          key={field.key}
                          form={form}
                          index={field.name}
                          onRemove={() => remove(field.name)}
                        />
                      ))}
                      <Button
                        type="dashed"
                        icon={<PlusOutlined />}
                        block
                        onClick={() => add({ subjectType: 'USER', subjectIds: [] })}
                      >
                        {t('pages.setting.security.password_policy.form.add_subject')}
                      </Button>
                    </>
                  )}
                </Form.List>
              </div>
            )}
          </Form.Item>
          <Form.Item
            name="excludedUserIds"
            label={t('pages.setting.security.password_policy.form.excluded_users')}
            extra={t('pages.setting.security.password_policy.form.excluded_users.help')}
          >
            <UserSelect
              searchUsers={searchPolicyUsers}
              fetchUsersByIds={fetchPolicyUsersByIds}
              mode="multiple"
              placeholder={t(
                'pages.setting.security.password_policy.form.excluded_users.placeholder'
              )}
            />
          </Form.Item>
          <PasswordPolicyFields />
          <FooterToolbar>
            <Button onClick={onCancel}>{t('pages.setting.security.password_policy.form.cancel')}</Button>
            <Button type="primary" loading={saving} onClick={() => form.submit()}>
              {t('pages.setting.security.password_policy.form.submit')}
            </Button>
          </FooterToolbar>
        </Form>
      </Spin>
    </ProCard>
  );
};

export default PolicyForm;
