import { useTranslation } from '@brainid/site-i18n/react';
import { randomString } from '@brainid/site-utils';
import { ModalForm, ProFormText, ProFormTextArea } from '@ant-design/pro-components';
import { Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

export interface AppGroupFormValues {
  id?: string;
  name?: string;
  code?: string;
  remark?: string;
}

export interface CreateModalProps {
  open: boolean;
  onFinish: (formData: AppGroupFormValues) => Promise<boolean | void>;
  onCancel: () => void;
}

export const CreateModal = ({ open, onCancel, onFinish }: CreateModalProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<AppGroupFormValues>();
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (open) {
      form.setFieldsValue({ code: randomString(9) });
    }
  }, [open, form]);

  return (
    <ModalForm<AppGroupFormValues>
      title={t('pages.app_group.create.modal_form.title')}
      form={form}
      open={open}
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      width="500px"
      layout="horizontal"
      labelAlign="right"
      preserve={false}
      autoFocusFirstInput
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
          label={t('pages.app_group.modal_form.name')}
          name="name"
          placeholder={t('pages.app_group.modal_form.name.placeholder')}
          fieldProps={{ maxLength: 8 }}
          rules={[
            {
              required: true,
              message: t('pages.app_group.modal_form.name.rule.0.message')
            }
          ]}
        />
        <ProFormText
          label={t('pages.app_group.modal_form.code')}
          placeholder={t('pages.app_group.modal_form.code.placeholder')}
          name="code"
          rules={[
            {
              required: true,
              message: t('pages.app_group.modal_form.code.rule.0.message')
            }
          ]}
        />
        <ProFormTextArea
          label={t('pages.app_group.modal_form.remark')}
          name="remark"
          fieldProps={{
            placeholder: t('pages.app_group.modal_form.remark.placeholder'),
            rows: 2,
            maxLength: 20,
            autoComplete: 'off',
            showCount: true
          }}
        />
      </Spin>
    </ModalForm>
  );
};

export default CreateModal;
