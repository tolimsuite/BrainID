import { Reveal } from '@brainid/site-motion';
import type { ReactElement } from 'react';

import useFieldStyles from '../field-style';
import { CaptchaField } from './captcha-field';
import { RecipientField } from './recipient-field';

export const OtpFields = (): ReactElement => {
  const { styles } = useFieldStyles();

  return (
    <Reveal className={styles.field}>
      <RecipientField />
      <CaptchaField />
    </Reveal>
  );
};
