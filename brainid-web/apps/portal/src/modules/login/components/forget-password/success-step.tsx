import { useTranslation } from '@brainid/site-i18n/react';
import { Title } from '@brainid/site-ui';
import { Button, Typography } from 'antd';
import type { ReactElement } from 'react';

const { Paragraph } = Typography;

export interface SuccessStepProps {
  countdown: number;
  onClose: () => void;
}

export const SuccessStep = ({ countdown, onClose }: SuccessStepProps): ReactElement => {
  const t = useTranslation();

  return (
    <div style={{ textAlign: 'center' }}>
      <Title size="h1" title={t('pages.login.forget-password.success')} />
      <Paragraph>{t('pages.login.forget-password.success.desc')}</Paragraph>
      <Paragraph type="secondary">
        {countdown} {t('pages.login.forget-password.back-time')}
      </Paragraph>
      <Button type="primary" size="large" onClick={onClose}>
        {t('app.return')}
      </Button>
    </div>
  );
};
