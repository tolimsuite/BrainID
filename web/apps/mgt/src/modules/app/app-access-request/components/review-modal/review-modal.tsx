import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormTextArea } from '@ant-design/pro-components';
import { Form, Spin } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import type {
  AppAccessRequestReviewFormValues,
  ReviewMode
} from '../../data';

export interface ReviewModalProps {
  open: boolean;
  mode: ReviewMode;
  onCancel: () => void;
  onFinish: (values: AppAccessRequestReviewFormValues) => Promise<boolean>;
}

export const ReviewModal = ({
  open,
  mode,
  onCancel,
  onFinish
}: ReviewModalProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<AppAccessRequestReviewFormValues>();
  const [loading, setLoading] = useState(false);

  return (
    <ModalForm<AppAccessRequestReviewFormValues>
      title={
        mode === 'approve'
          ? t('pages.app.access_request.modal.approve.title')
          : t('pages.app.access_request.modal.reject.title')
      }
      form={form}
      open={open}
      width={520}
      layout="horizontal"
      labelCol={{ span: 6 }}
      wrapperCol={{ span: 18 }}
      preserve={false}
      autoFocusFirstInput
      modalProps={{
        destroyOnHidden: true,
        onCancel: () => {
          form.resetFields();
          onCancel();
        }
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
        <ProFormTextArea
          label={t('pages.app.access_request.modal.remark')}
          name="remark"
          placeholder={t('pages.app.access_request.modal.remark.placeholder')}
          fieldProps={{
            rows: 4,
            maxLength: 500,
            showCount: true,
            autoComplete: 'off'
          }}
        />
      </Spin>
    </ModalForm>
  );
};

export default ReviewModal;
