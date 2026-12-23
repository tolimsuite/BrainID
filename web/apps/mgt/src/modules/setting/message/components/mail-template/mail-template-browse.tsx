import { useTranslation } from '@brainid/site-i18n/react';
import { Modal } from 'antd';
import type { ReactElement, ReactNode } from 'react';

export interface MailTemplateBrowseProps {
  title?: ReactNode;
  visible: boolean;
  content: string;
  onCancel: () => void;
}

export const MailTemplateBrowse = ({
  title,
  visible,
  content,
  onCancel
}: MailTemplateBrowseProps): ReactElement => {
  const t = useTranslation();
  return (
    <Modal
      title={title}
      open={visible}
      closable
      destroyOnHidden
      width="800px"
      onCancel={onCancel}
      onOk={onCancel}
    >
      <iframe
        title={t('app.preview')}
        sandbox=""
        srcDoc={content}
        style={{ width: '100%', height: '60vh', border: 0 }}
      />
    </Modal>
  );
};

export default MailTemplateBrowse;
