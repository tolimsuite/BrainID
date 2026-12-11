import { MobileOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProFormText } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

import { isEmailOrValidPhone } from '../../model';

export const RecipientField = (): ReactElement => {
  const t = useTranslation();

  return (
    <ProFormText
      name="recipient"
      fieldProps={{
        size: 'large',
        prefix: <MobileOutlined className="icon" />,
        autoComplete: 'off'
      }}
      placeholder={t('pages.login.recipient.placeholder')}
      rules={[
        { required: true, message: t('pages.login.recipient.required') },
        {
          validateTrigger: 'onBlur',
          validator: async (_rule, value?: string) => {
            if (!value) {
              return;
            }
            if (!isEmailOrValidPhone(value)) {
              throw new Error(t('pages.login.recipient.invalid'));
            }
          }
        }
      ]}
    />
  );
};
