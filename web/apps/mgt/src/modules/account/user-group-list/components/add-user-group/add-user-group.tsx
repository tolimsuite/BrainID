import { useTranslation } from '@brainid/site-i18n/react';
import { randomString } from '@brainid/site-utils';
import { ModalForm, ProFormRadio, ProFormText, ProFormTextArea } from '@ant-design/pro-components';
import { Form, Spin, Typography } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { RuleEditor, RulePreview, countRuleConditions, createRule } from '../../../user-group-rule';
import type { RuleGroup } from '../../../user-group-rule';
import type { UserGroupFormValues, UserGroupType } from './data';

export interface AddUserGroupProps {
  visible: boolean;
  initialGroupType?: UserGroupType;
  onFinish: (formData: UserGroupFormValues) => Promise<boolean | void>;
  onCancel: () => void;
}

const layout = {
  labelCol: { span: 4 },
  wrapperCol: { span: 20 }
};

export const AddUserGroup = ({
  visible,
  initialGroupType = 'static',
  onFinish,
  onCancel
}: AddUserGroupProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<UserGroupFormValues>();
  const [loading, setLoading] = useState(false);
  const watchedGroupType = Form.useWatch('groupType', form);
  const watchedRule = Form.useWatch('filterRule', form);
  const groupType = watchedGroupType ?? initialGroupType;
  const isDynamic = groupType === 'dynamic';
  const currentRule: RuleGroup = watchedRule ?? createRule();

  useEffect(() => {
    if (visible) {
      form.resetFields();
      form.setFieldsValue({
        code: randomString(9),
        groupType: initialGroupType,
        filterRule: createRule()
      });
    }
  }, [visible, initialGroupType, form]);

  return (
    <ModalForm<UserGroupFormValues>
      title={
        isDynamic
          ? t('pages.account.user_group_list.form.title_dynamic')
          : t('pages.account.user_group_list.form.title')
      }
      form={form}
      scrollToFirstError
      {...layout}
      layout="horizontal"
      labelAlign="right"
      preserve={false}
      width={isDynamic ? 960 : 500}
      open={visible}
      modalProps={{
        maskClosable: true,
        destroyOnHidden: true,
        onCancel
      }}
      onFinish={async (values) => {
        setLoading(true);
        try {
          return await onFinish(values);
        } finally {
          setLoading(false);
        }
      }}
    >
      <Spin spinning={loading}>
        <ProFormRadio.Group
          name="groupType"
          label={t('pages.account.user_group.form.group_type')}
          radioType="button"
          fieldProps={{ buttonStyle: 'solid' }}
          options={[
            {
              label: t('pages.account.user_group.form.group_type.static'),
              value: 'static'
            },
            {
              label: t('pages.account.user_group.form.group_type.dynamic'),
              value: 'dynamic'
            }
          ]}
        />
        <Form.Item wrapperCol={{ offset: 4, span: 20 }}>
          <Typography.Paragraph type="secondary" style={{ marginBottom: 8 }}>
            {isDynamic
              ? t('pages.account.user_group.form.group_type.dynamic_desc')
              : t('pages.account.user_group.form.group_type.static_desc')}
          </Typography.Paragraph>
        </Form.Item>
        <ProFormText
          name="name"
          label={t('pages.account.user_group_list.form.name')}
          placeholder={t('pages.account.user_group_list.form.name.placeholder')}
          fieldProps={{ maxLength: 8 }}
          rules={[
            {
              required: true,
              message: t('pages.account.user_group_list.form.name.rule.0.message')
            }
          ]}
        />
        <ProFormText
          name="code"
          label={t('pages.account.user_group_list.form.code')}
          placeholder={t('pages.account.user_group_list.form.code.placeholder')}
          rules={[
            {
              required: true,
              message: t('pages.account.user_group_list.form.code.rule.0.message')
            },
            {
              pattern: /^[A-Za-z0-9_-]*$/,
              message: t('pages.account.user_group_list.form.code.rule.1.message')
            }
          ]}
        />
        <ProFormTextArea
          name="remark"
          fieldProps={{ rows: 2, maxLength: 20, showCount: true }}
          placeholder={t('pages.account.user_group_list.form.remark.placeholder')}
          label={t('pages.account.user_group_list.form.remark')}
        />
        {isDynamic && (
          <>
            <Form.Item
              name="filterRule"
              label={t('pages.account.user_group.form.filter_rule')}
              rules={[
                {
                  validator: async (_rule, value: RuleGroup | undefined) => {
                    if (!value || countRuleConditions(value) === 0) {
                      throw new Error(
                        t('pages.account.user_group_list.form.filter_rule.required')
                      );
                    }
                  }
                }
              ]}
            >
              <RuleEditor />
            </Form.Item>
            <Form.Item wrapperCol={{ offset: 4, span: 20 }}>
              <RulePreview rule={currentRule} />
            </Form.Item>
          </>
        )}
      </Spin>
    </ModalForm>
  );
};

export default AddUserGroup;
