import { useTranslation } from '@brainid/site-i18n/react';
import { Col, Form, Input, InputNumber, Radio, Row, Switch } from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import InternalWeakPasswordLib from './internal-weak-password-lib';
import useStyles from '../style';

export const PasswordPolicyFields = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const form = Form.useFormInstance();
  const historyPasswordCheck = Form.useWatch('historyPasswordCheck', form);
  const weakPasswordCheck = Form.useWatch('weakPasswordCheck', form);
  const [internalWeakPasswordLibVisible, setInternalWeakPasswordLibVisible] = useState(false);

  return (
    <>
      <Form.Item
        label={t('pages.setting.security.password_policy.password_length_limit')}
        className={styles.passwordLength}
        required
      >
        <Row gutter={[8, 8]}>
          <Col xs={10} sm={10} md={8} lg={8} xl={6}>
            <Form.Item
              label={t('pages.setting.security.password_policy.password_least_length')}
              name="passwordLeastLength"
              dependencies={['passwordBiggestLength']}
              rules={[
                { required: true },
                ({ getFieldValue }) => ({
                  validator: async (_rule, value?: number) => {
                    const max = getFieldValue('passwordBiggestLength') as number | undefined;
                    if (value !== undefined && max !== undefined && value > max) {
                      throw new Error(
                        t(
                          'pages.setting.security.password_policy.password_length_range_invalid'
                        )
                      );
                    }
                  }
                })
              ]}
            >
              <InputNumber min={6} max={30} />
            </Form.Item>
          </Col>
          <Col xs={10} sm={10} md={8} lg={8} xl={6}>
            <Form.Item
              label={t('pages.setting.security.password_policy.password_biggest_length')}
              name="passwordBiggestLength"
              style={{ float: 'right' }}
              dependencies={['passwordLeastLength']}
              rules={[
                { required: true },
                ({ getFieldValue }) => ({
                  validator: async (_rule, value?: number) => {
                    const min = getFieldValue('passwordLeastLength') as number | undefined;
                    if (value !== undefined && min !== undefined && value < min) {
                      throw new Error(
                        t(
                          'pages.setting.security.password_policy.password_length_range_invalid'
                        )
                      );
                    }
                  }
                })
              ]}
            >
              <InputNumber min={1} max={30} />
            </Form.Item>
          </Col>
        </Row>
      </Form.Item>
      <Form.Item
        label={t('pages.setting.security.password_policy.password_complexity')}
        name="passwordComplexity"
        className={styles.passwordComplexity}
        rules={[{ required: true }]}
      >
        <Radio.Group
          options={[
            { value: '0', label: t('pages.setting.security.password_policy.0') },
            { value: '1', label: t('pages.setting.security.password_policy.1') },
            { value: '2', label: t('pages.setting.security.password_policy.2') },
            { value: '3', label: t('pages.setting.security.password_policy.3') },
            { value: '4', label: t('pages.setting.security.password_policy.4') },
            { value: '5', label: t('pages.setting.security.password_policy.5') }
          ]}
        />
      </Form.Item>
      <Form.Item
        label={t('pages.setting.security.password_policy.password_expiration_check')}
        extra={t('pages.setting.security.password_policy.password_expiration_check.tooltip')}
        required
      >
        <Row gutter={[8, 8]}>
          <Col xs={10} sm={11} md={9} lg={8} xl={6}>
            <Form.Item
              label={t(
                'pages.setting.security.password_policy.password_expiration_check.expiration-date'
              )}
              className={styles.expirationDate}
              required
            >
              <Form.Item name="passwordValidDays" noStyle rules={[{ required: true }]}>
                <InputNumber min={7} max={365} />
              </Form.Item>
              <span>
                &nbsp;
                {t('pages.setting.security.password_policy.password_expiration_check.day')}
              </span>
            </Form.Item>
          </Col>
          <Col xs={12} sm={13} md={12} lg={9} xl={8}>
            <Form.Item
              label={t('pages.setting.security.password_policy.before_expiration')}
              required
              className={styles.expirationDate}
            >
              <Form.Item
                name="passwordValidWarnBeforeDays"
                noStyle
                rules={[{ required: true }]}
              >
                <InputNumber min={7} max={30} />
              </Form.Item>
              <span>
                &nbsp;
                {t('pages.setting.security.password_policy.before_expiration.day')}
              </span>
            </Form.Item>
          </Col>
        </Row>
      </Form.Item>
      <Form.Item
        name="notSameChars"
        label={t('pages.setting.security.password_policy.password_same_characters')}
        extra={t('pages.setting.security.password_policy.password_same_characters.tooltip')}
        rules={[{ required: true }]}
      >
        <InputNumber min={1} max={10} />
      </Form.Item>
      <Form.Item
        name="includeAccountCheck"
        label={t('pages.setting.security.password_policy.user_info_check')}
        extra={t('pages.setting.security.password_policy.user_info_check.tooltip')}
        valuePropName="checked"
      >
        <Switch />
      </Form.Item>
      <Form.Item
        name="historyPasswordCheck"
        label={t('pages.setting.security.password_policy.hist_password_check')}
        extra={t('pages.setting.security.password_policy.hist_password_check.tooltip')}
        valuePropName="checked"
        className={historyPasswordCheck ? undefined : styles.historyPasswordCheck}
      >
        <Switch />
      </Form.Item>
      {historyPasswordCheck && (
        <Row className={styles.historyPasswordCheckCountRow}>
          <Col offset={5} span={19}>
            <Form.Item
              label={t('pages.setting.security.password_policy.range_password_history')}
              tooltip={t(
                'pages.setting.security.password_policy.range_password_history.tooltip'
              )}
              labelCol={{ span: 6 }}
              wrapperCol={{ span: 18 }}
              labelAlign="left"
              className={styles.historyPasswordCheckCount}
            >
              <Form.Item name="historyPasswordCheckCount" noStyle rules={[{ required: true }]}>
                <InputNumber min={1} max={10} />
              </Form.Item>
            </Form.Item>
          </Col>
        </Row>
      )}
      <Form.Item
        label={t('pages.setting.security.password_policy.illegal-character-sequences')}
        name="illegalSequenceCheck"
        valuePropName="checked"
        extra={t(
          'pages.setting.security.password_policy.illegal_character_sequences.tooltip'
        )}
      >
        <Switch />
      </Form.Item>
      <Form.Item
        label={t('pages.setting.security.password_policy.weak_password_checking')}
        extra={t('pages.setting.security.password_policy.weak_password_checking.tooltip')}
      >
        <Form.Item noStyle name="weakPasswordCheck" valuePropName="checked">
          <Switch />
        </Form.Item>
        {weakPasswordCheck && (
          <span>
            <a
              href="#"
              onClick={(event) => {
                event.preventDefault();
                setInternalWeakPasswordLibVisible(true);
              }}
            >
              &nbsp;
              {t(
                'pages.setting.security.password_policy.weak_password_checking.password_library'
              )}
            </a>
          </span>
        )}
      </Form.Item>
      {weakPasswordCheck && (
        <Form.Item
          label={t('pages.setting.security.password_policy.other_weak_passwords')}
          name="customWeakPassword"
          extra={t('pages.setting.security.password_policy.other_weak_passwords.extra')}
        >
          <Input.TextArea rows={3} />
        </Form.Item>
      )}
      <InternalWeakPasswordLib
        visible={internalWeakPasswordLibVisible}
        onCancel={() => {
          setInternalWeakPasswordLibVisible(false);
        }}
      />
    </>
  );
};

export default PasswordPolicyFields;
