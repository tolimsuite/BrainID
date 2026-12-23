import { useTranslation } from '@brainid/site-i18n/react';
import { randomString } from '@brainid/site-utils';
import { ModalForm, ProFormText, ProFormTextArea } from '@ant-design/pro-components';
import { Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';
import { useForm } from 'antd/es/form/Form';

import type { UserGroupFormValues } from './data';

export interface AddUserGroupProps {
  visible: boolean;
  onFinish: (formData: UserGroupFormValues) => Promise<boolean | void>;
  onCancel: () => void;
}

const layout = {
  labelCol: { span: 4 },
  wrapperCol: { span: 20 }
};

export const AddUserGroup = ({
  visible,
  onFinish,
  onCancel
}: AddUserGroupProps): ReactElement => {
  const t = useTranslation();
  const [form] = useForm<UserGroupFormValues>();
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (visible) {
      form.setFieldsValue({ code: randomString(9) });
    }
  }, [visible, form]);

  return (
    <ModalForm<UserGroupFormValues>
      title={t('pages.account.user_group_list.form.title')}
      form={form}
      scrollToFirstError
      {...layout}
      layout="horizontal"
      labelAlign="right"
      preserve={false}
      width="500px"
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
      </Spin>
    </ModalForm>
  );
};

export default AddUserGroup;
