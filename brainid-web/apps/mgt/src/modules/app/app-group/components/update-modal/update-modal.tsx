import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormText, ProFormTextArea } from '@ant-design/pro-components';
import { Form, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { getAppGroup } from '../../service';
import type { AppGroupFormValues } from '../create-modal/create-modal';

export interface UpdateModalProps {
  id: string;
  open: boolean;
  afterClose: () => void;
  onFinish: (formData: AppGroupFormValues) => Promise<void>;
  onCancel: () => void;
}

export const UpdateModal = ({
  id,
  open,
  onCancel,
  onFinish,
  afterClose
}: UpdateModalProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<AppGroupFormValues>();
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (open) {
      setLoading(true);
      void getAppGroup(id)
        .then((result) => {
          if (result) {
            form.setFieldsValue({
              id: result.id,
              name: result.name,
              code: result.code,
              remark: result.remark
            });
          }
        })
        .finally(() => {
          setLoading(false);
        });
    }
  }, [open, id, form]);

  return (
    <ModalForm<AppGroupFormValues>
      title={t('pages.app_group.update.modal_form.title')}
      form={form}
      open={open}
      labelCol={{ span: 4 }}
      wrapperCol={{ span: 20 }}
      width="500px"
      labelAlign="right"
      preserve={false}
      layout="horizontal"
      autoFocusFirstInput
      modalProps={{
        maskClosable: true,
        destroyOnHidden: true,
        onCancel,
        afterClose
      }}
      onFinish={async (values) => {
        setLoading(true);
        try {
          await onFinish(values);
        } finally {
          setLoading(false);
        }
      }}
    >
      <Spin spinning={loading}>
        <ProFormText hidden name="id" />
        <ProFormText
          label={t('pages.app_group.modal_form.name')}
          name="name"
          rules={[
            {
              required: true,
              message: t('pages.app_group.modal_form.name.rule.0.message')
            }
          ]}
          fieldProps={{ maxLength: 8 }}
        />
        <ProFormText
          label={t('pages.app_group.modal_form.code')}
          name="code"
          readonly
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

export default UpdateModal;
