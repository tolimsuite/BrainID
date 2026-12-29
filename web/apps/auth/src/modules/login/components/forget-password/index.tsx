import { LeftOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition, Reveal } from '@brainid/site-motion';
import { Title } from '@brainid/site-ui';
import { Button, message } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { prepareForgetPassword, resetForgottenPassword } from '../../requests';
import useFieldStyles from '../field-style';
import { CodeStep } from './code-step';
import { PasswordStep } from './password-step';
import { SuccessStep } from './success-step';

type Step = 1 | 2 | 3;

function readErrorMessage(reason: unknown): string | undefined {
  if (typeof reason !== 'object' || reason === null || !('response' in reason)) {
    return undefined;
  }
  const data = (reason as { response?: { data?: { message?: unknown } } }).response?.data;
  return typeof data?.message === 'string' && data.message ? data.message : undefined;
}

export interface ForgetPasswordProps {
  onClose: () => void;
}

export const ForgetPassword = ({ onClose }: ForgetPasswordProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useFieldStyles();
  const [step, setStep] = useState<Step>(1);
  const [recipient, setRecipient] = useState('');
  const [countdown, setCountdown] = useState(3);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (step !== 3) {
      return;
    }
    if (countdown === 0) {
      onClose();
      return;
    }
    const timer = setTimeout(() => setCountdown((value) => value - 1), 1000);
    return () => clearTimeout(timer);
  }, [countdown, onClose, step]);

  const handlePrepare = async (values: { recipient: string; code: string }): Promise<void> => {
    setSubmitting(true);
    try {
      const result = await prepareForgetPassword(values.recipient, values.code);
      if (!result.success) {
        message.error(result.message ?? t('pages.login.captcha.mistake'));
        return;
      }
      setRecipient(values.recipient);
      setStep(2);
    } catch (reason) {
      message.error(readErrorMessage(reason) ?? t('pages.login.network-error'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleReset = async (values: { newPassword: string }): Promise<void> => {
    setSubmitting(true);
    try {
      const result = await resetForgottenPassword(values.newPassword);
      if (!result.success) {
        message.error(result.message ?? t('pages.login.error-message'));
        return;
      }
      if (result.result !== true) {
        message.error(result.message ?? t('pages.login.forget-password.expired'));
        setStep(1);
        return;
      }
      setStep(3);
    } catch (reason) {
      message.error(readErrorMessage(reason) ?? t('pages.login.network-error'));
    } finally {
      setSubmitting(false);
    }
  };

  if (step === 3) {
    return (
      <Reveal>
        <SuccessStep countdown={countdown} onClose={onClose} />
      </Reveal>
    );
  }

  return (
    <Reveal className={styles.field}>
      <Button
        style={{ paddingLeft: 0 }}
        type="text"
        icon={<LeftOutlined />}
        onClick={() => (step === 2 ? setStep(1) : onClose())}
      >
        {t('app.return')}
      </Button>
      <Title size="h1" title={t('pages.login.forget-password')} />
      <PageTransition transitionKey={String(step)}>
        {step === 1 ? (
          <CodeStep submitting={submitting} onSubmit={handlePrepare} />
        ) : (
          <PasswordStep recipient={recipient} submitting={submitting} onSubmit={handleReset} />
        )}
      </PageTransition>
    </Reveal>
  );
};

export default ForgetPassword;
