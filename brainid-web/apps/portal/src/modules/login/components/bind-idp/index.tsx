import { LeftOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Title } from '@brainid/site-ui';
import { Button, message, Typography } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { bindIdp, redirectToJump } from '../../requests';
import useFieldStyles from '../field-style';
import { BindIdpForm } from './form';

const { Paragraph } = Typography;

export interface BindIdpProps {
  redirectUri?: string;
  onBack: () => void;
}

export const BindIdp = ({ redirectUri, onBack }: BindIdpProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useFieldStyles();
  const [submitting, setSubmitting] = useState(false);

  const handleFinish = async (values: {
    username: string;
    password: string;
  }): Promise<void> => {
    setSubmitting(true);
    try {
      const result = await bindIdp(values.username, values.password, redirectUri);
      if (result.success) {
        redirectToJump();
        return;
      }
      message.error(result.message ?? t('pages.login.error-message'));
    } catch {
      // Transport failures (502/network) carry no envelope; show a friendly copy instead.
      message.error(t('pages.login.network-error'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className={styles.field}>
      <Button style={{ paddingLeft: 0 }} type="text" icon={<LeftOutlined />} onClick={onBack}>
        {t('app.return')}
      </Button>
      <Title size="h1" title={t('pages.login.bind-idp')} />
      <Paragraph>{t('pages.login.bind-idp.desc')}</Paragraph>
      <BindIdpForm submitting={submitting} onSubmit={handleFinish} />
    </div>
  );
};

export default BindIdp;
