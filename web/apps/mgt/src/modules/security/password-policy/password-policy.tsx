import { useTranslation } from '@brainid/site-i18n/react';
import { Container, PageContainer } from '@brainid/site-ui';
import {
  FooterToolbar,
  ProCard,
  ProForm,
  ProFormDependency,
  ProFormItem,
  ProFormRadio,
  ProFormSwitch,
  ProFormTextArea
} from '@ant-design/pro-components';
import { App, Col, Form, InputNumber, Row, Spin, Switch } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import InternalWeakPasswordLib from './components/internal-weak-password-lib';
import { getPasswordPolicyConfig, savePasswordPolicyConfig } from './service';
import useStyles from './style';

const layout = {
  labelCol: { span: 4 },
  wrapperCol: { span: 20 }
};

export const PasswordPolicy = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const [form] = Form.useForm();
  const { message } = App.useApp();
  const [internalWeakPasswordLibVisible, setInternalWeakPasswordLibVisible] = useState(false);
  const [spinning, setSpinning] = useState(true);

  useEffect(() => {
    let active = true;
    setSpinning(true);
    void getPasswordPolicyConfig()
      .then((result) => {
        if (active && result) {
          form.setFieldsValue({ ...result });
        }
      })
      .finally(() => {
        if (active) {
          setSpinning(false);
        }
      });
    return () => {
      active = false;
    };
  }, [form]);

  return (
    <PageContainer content={t('pages.setting.security.desc')}>
      <ProCard>
        <Container>
          <ProForm
            form={form}
            scrollToFirstError
            {...layout}
            layout="horizontal"
            labelAlign="left"
            onFinish={async (values) => {
              setSpinning(true);
              const { success } = await savePasswordPolicyConfig(
                values as Parameters<typeof savePasswordPolicyConfig>[0]
              ).finally(() => {
                setSpinning(false);
              });
              if (success) {
                message.success(t('app.save_success'));
              }
            }}
            submitter={{
              render: (_, dom) => <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>,
              resetButtonProps: { style: { display: 'none' } }
            }}
          >
            <Spin spinning={spinning}>
              <ProFormItem
                label={t('pages.setting.security.password_policy.password_length_limit')}
                className={styles.passwordLength}
                required
              >
                <Row gutter={[8, 8]}>
                  <Col xs={10} sm={10} md={8} lg={8} xl={6}>
                    <Form.Item
                      label={t(
                        'pages.setting.security.password_policy.password_least_length'
                      )}
                      name="passwordLeastLength"
                      dependencies={['passwordBiggestLength']}
                      rules={[
                        { required: true },
                        ({ getFieldValue }) => ({
                          validator: async (_rule, value?: number) => {
                            const max = getFieldValue('passwordBiggestLength') as number | undefined;
                            if (value !== undefined && max !== undefined && value > max) {
                              throw new Error(
                                t('pages.setting.security.password_policy.password_length_range_invalid')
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
                      label={t(
                        'pages.setting.security.password_policy.password_biggest_length'
                      )}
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
                                t('pages.setting.security.password_policy.password_length_range_invalid')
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
              </ProFormItem>
              <ProFormRadio.Group
                label={t('pages.setting.security.password_policy.password_complexity')}
                name="passwordComplexity"
                layout="vertical"
                options={[
                  { value: '0', label: t('pages.setting.security.password_policy.0') },
                  { value: '1', label: t('pages.setting.security.password_policy.1') },
                  { value: '2', label: t('pages.setting.security.password_policy.2') },
                  { value: '3', label: t('pages.setting.security.password_policy.3') },
                  { value: '4', label: t('pages.setting.security.password_policy.4') },
                  { value: '5', label: t('pages.setting.security.password_policy.5') }
                ]}
                formItemProps={{ className: styles.passwordComplexity }}
                rules={[{ required: true }]}
              />
              <ProFormItem
                label={t(
                  'pages.setting.security.password_policy.password_expiration_check'
                )}
                extra={t(
                  'pages.setting.security.password_policy.password_expiration_check.tooltip'
                )}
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
                        {t(
                          'pages.setting.security.password_policy.password_expiration_check.day'
                        )}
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
              </ProFormItem>
              <ProFormItem
                name="notSameChars"
                label={t(
                  'pages.setting.security.password_policy.password_same_characters'
                )}
                extra={t(
                  'pages.setting.security.password_policy.password_same_characters.tooltip'
                )}
                rules={[{ required: true }]}
              >
                <InputNumber min={1} max={10} />
              </ProFormItem>
              <ProFormSwitch
                name="includeAccountCheck"
                label={t('pages.setting.security.password_policy.user_info_check')}
                extra={t('pages.setting.security.password_policy.user_info_check.tooltip')}
              />
              <ProFormDependency name={['historyPasswordCheck']}>
                {({ historyPasswordCheck }) => (
                  <>
                    <ProFormSwitch
                      name="historyPasswordCheck"
                      label={t(
                        'pages.setting.security.password_policy.hist_password_check'
                      )}
                      extra={t(
                        'pages.setting.security.password_policy.hist_password_check.tooltip'
                      )}
                      formItemProps={{
                        ...(!historyPasswordCheck && {
                          className: styles.historyPasswordCheck
                        })
                      }}
                    />
                    {historyPasswordCheck && (
                      <Row style={{ marginBottom: 15 }}>
                        <Col offset={5} span={19}>
                          <Form.Item
                            label={t(
                              'pages.setting.security.password_policy.range_password_history'
                            )}
                            tooltip={t(
                              'pages.setting.security.password_policy.range_password_history.tooltip'
                            )}
                            labelCol={{ span: 6 }}
                            wrapperCol={{ span: 18 }}
                            labelAlign="left"
                            className={styles.historyPasswordCheckCount}
                          >
                            <Form.Item
                              name="historyPasswordCheckCount"
                              noStyle
                              rules={[{ required: true }]}
                            >
                              <InputNumber min={1} max={10} />
                            </Form.Item>
                          </Form.Item>
                        </Col>
                      </Row>
                    )}
                  </>
                )}
              </ProFormDependency>
              <Form.Item
                label={t(
                  'pages.setting.security.password_policy.illegal-character-sequences'
                )}
                name="illegalSequenceCheck"
                valuePropName="checked"
                extra={t(
                  'pages.setting.security.password_policy.illegal_character_sequences.tooltip'
                )}
              >
                <Switch />
              </Form.Item>
              <ProFormItem
                label={t('pages.setting.security.password_policy.weak_password_checking')}
                extra={t(
                  'pages.setting.security.password_policy.weak_password_checking.tooltip'
                )}
              >
                <Form.Item noStyle name="weakPasswordCheck" valuePropName="checked">
                  <Switch />
                </Form.Item>
                <ProFormDependency name={['weakPasswordCheck']}>
                  {({ weakPasswordCheck }) =>
                    weakPasswordCheck && (
                      <span>
                        <a
                          onClick={() => {
                            setInternalWeakPasswordLibVisible(true);
                          }}
                         href="#" onClickCapture={(event) => event.preventDefault()}>
                          &nbsp;
                          {t(
                            'pages.setting.security.password_policy.weak_password_checking.password_library'
                          )}
                        </a>
                      </span>
                    )
                  }
                </ProFormDependency>
              </ProFormItem>
              <ProFormDependency name={['weakPasswordCheck']}>
                {({ weakPasswordCheck }) =>
                  weakPasswordCheck && (
                    <ProFormTextArea
                      label={t(
                        'pages.setting.security.password_policy.other_weak_passwords'
                      )}
                      name="customWeakPassword"
                      extra={t(
                        'pages.setting.security.password_policy.other_weak_passwords.extra'
                      )}
                      fieldProps={{ rows: 3 }}
                    />
                  )
                }
              </ProFormDependency>
            </Spin>
          </ProForm>
        </Container>
      </ProCard>
      <InternalWeakPasswordLib
        visible={internalWeakPasswordLibVisible}
        onCancel={() => {
          setInternalWeakPasswordLibVisible(false);
        }}
      />
    </PageContainer>
  );
};

export default PasswordPolicy;
