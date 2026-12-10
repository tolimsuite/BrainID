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
      <div dangerouslySetInnerHTML={{ __html: content }} />
    </Modal>
  );
};

export default MailTemplateBrowse;
