import { useTranslation } from '@brainid/site-i18n/react';
import { ModalForm, ProFormTextArea } from '@ant-design/pro-components';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { appDisplayName, resolveAccessStatus } from '../model';
import type { UcAppListItem } from '../model';

interface AccessRequestFormValues {
  reason?: string;
}

export interface AccessRequestModalProps {
  app: UcAppListItem;
  onCancel: () => void;
  onSubmit: (reason: string) => Promise<boolean>;
}

export const AccessRequestModal = ({
  app,
  onCancel,
  onSubmit
}: AccessRequestModalProps): ReactElement => {
  const t = useTranslation();
  const [submitting, setSubmitting] = useState(false);
  const isReapply = resolveAccessStatus(app) === 'rejected';
  const name = appDisplayName(app) || t('page.apps.unnamed');

  return (
    <ModalForm<AccessRequestFormValues>
      title={t(isReapply ? 'page.apps.form.title.reapply' : 'page.apps.form.title.apply', {
        name
      })}
      width={520}
      layout="vertical"
      open
      autoFocusFirstInput
      preserve={false}
      initialValues={{ reason: app.requestReason ?? '' }}
      modalProps={{
        destroyOnHidden: true,
        mask: { closable: false },
        onCancel
      }}
      submitter={{
        searchConfig: { submitText: t('page.apps.form.submit') },
        resetButtonProps: { style: { display: 'none' } },
        submitButtonProps: { loading: submitting }
      }}
      onFinish={async (values) => {
        setSubmitting(true);
        try {
          return await onSubmit(values.reason ?? '');
        } finally {
          setSubmitting(false);
        }
      }}
    >
      <ProFormTextArea
        name="reason"
        label={t('page.apps.form.reason.label')}
        placeholder={t('page.apps.form.reason.placeholder')}
        rules={[{ max: 500, message: t('page.apps.form.reason.max') }]}
        fieldProps={{
          maxLength: 500,
          showCount: true,
          rows: 4,
          autoSize: { minRows: 4, maxRows: 8 }
        }}
      />
    </ModalForm>
  );
};

export default AccessRequestModal;
