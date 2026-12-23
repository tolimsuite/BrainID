import { useTranslation } from '@brainid/site-i18n/react';
import { List, Modal, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { getWeakPasswordLib } from '../service';

export interface InternalWeakPasswordLibProps {
  visible: boolean;
  onCancel?: () => void;
}

export const InternalWeakPasswordLib = ({
  visible,
  onCancel
}: InternalWeakPasswordLibProps): ReactElement => {
  const t = useTranslation();
  const [data, setData] = useState<string[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!visible) {
      return;
    }
    setLoading(true);
    void getWeakPasswordLib()
      .then((result) => {
        setData(result.map((item) => item.value));
      })
      .finally(() => {
        setLoading(false);
      });
  }, [visible]);

  return (
    <Modal
      open={visible}
      title={t(
        'pages.setting.security.password_policy.weak_password_checking.password_library'
      )}
      footer={null}
      onCancel={onCancel}
      destroyOnHidden
    >
      <Spin spinning={loading}>
        <List
          size="small"
          dataSource={data}
          pagination={{ simple: true }}
          renderItem={(item) => <List.Item>{item}</List.Item>}
        />
      </Spin>
    </Modal>
  );
};

export default InternalWeakPasswordLib;
