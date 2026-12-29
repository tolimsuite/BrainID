import { LockOutlined, UserOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { ProFormField, ProFormText } from '@ant-design/pro-components';
import { Input } from 'antd';
import type { ReactElement } from 'react';

import useFieldStyles from '../field-style';

export const UsernamePassword = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useFieldStyles();

  return (
    <Reveal className={styles.field}>
      <ProFormText
        name="username"
        fieldProps={{
          size: 'large',
          prefix: <UserOutlined className="icon" />,
          autoComplete: 'off'
        }}
        placeholder={t('pages.login.username.placeholder')}
        rules={[{ required: true, message: t('pages.login.username.required') }]}
      />
      <ProFormField
        name="password"
        rules={[{ required: true, message: t('pages.login.password.required') }]}
      >
        <Input.Password
          size="large"
          autoComplete="off"
          prefix={<LockOutlined className="icon" />}
          placeholder={t('pages.login.password.placeholder')}
        />
      </ProFormField>
    </Reveal>
  );
};
