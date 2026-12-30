import { PlusOutlined } from '@ant-design/icons';
import { history } from '@@/core/history';
import type { AuthenticationPolicyResult, RegionOptionResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserSelect } from '@brainid/site-ui';
import { FooterToolbar, ProCard } from '@ant-design/pro-components';
import {
  App,
  Button,
  Checkbox,
  DatePicker,
  Divider,
  Form,
  Input,
  InputNumber,
  Radio,
  Select,
  Spin,
  Switch,
  Typography
} from 'antd';
import type { Dayjs } from 'dayjs';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import SubjectRow from './subject-row';
import type { AuthenticationPolicyFormValues } from '../data';
import {
  INITIAL_POLICY_FORM_VALUES,
  POLICY_MFA_METHODS,
  toPolicyFormValues,
  toPolicySaveParam
} from '../data';
import {
  createPolicy,
  fetchPolicyUsersByIds,
  getRegionOptions,
  searchPolicyUsers,
  updatePolicy
} from '../service';
import useStyles from '../style';

const REGION_MANAGEMENT_PATH = '/setting/geoip';

const POLICY_FORM_LAYOUT = {
  labelCol: {
    xs: { span: 24 },
    sm: { span: 7 },
    md: { span: 6 },
    xl: { span: 5 }
  },
  wrapperCol: {
    xs: { span: 24 },
    sm: { span: 17 },
    md: { span: 18 },
    xl: { span: 19 }
  }
};

export interface PolicyFormProps {
  policy?: AuthenticationPolicyResult;
  onCancel: () => void;
  onSaved: () => void;
}

export const PolicyForm = ({ policy, onCancel, onSaved }: PolicyFormProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const { styles } = useStyles();
  const [form] = Form.useForm<AuthenticationPolicyFormValues>();
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [regions, setRegions] = useState<RegionOptionResult[]>([]);

  const userScope = Form.useWatch('userScope', form);
  const timeScope = Form.useWatch('timeScope', form);
  const regionScope = Form.useWatch('regionScope', form);
  const effect = Form.useWatch('effect', form);
  const requireMfa = Form.useWatch('requireMfa', form);

  useEffect(() => {
    form.setFieldsValue(
      policy
        ? toPolicyFormValues(policy)
        : { ...INITIAL_POLICY_FORM_VALUES, name: t('pages.authn.authentication_policy.default_name') }
    );
  }, [form, policy, t]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    void getRegionOptions()
      .then((options) => {
        if (active) {
          setRegions(options);
        }
      })
      .catch(() => {
        if (active) {
          message.error(t('pages.authn.authentication_policy.form.load_failed'));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [message, t]);

  const handleFinish = async (values: AuthenticationPolicyFormValues): Promise<void> => {
    if (
      values.userScope === 'CUSTOM' &&
      !(values.subjects ?? []).some((subject) => (subject.subjectIds ?? []).length > 0)
    ) {
      message.error(t('pages.authn.authentication_policy.form.custom_scope.required'));
      return;
    }
    setSaving(true);
    try {
      const param = toPolicySaveParam(values);
      if (policy?.id) {
        const { success } = await updatePolicy(policy.id, param);
        if (!success) {
          message.error(t('pages.authn.authentication_policy.form.save_failed'));
          return;
        }
      } else {
        const { success } = await createPolicy(param);
        if (!success) {
          message.error(t('pages.authn.authentication_policy.form.save_failed'));
          return;
        }
      }
      message.success(t('pages.authn.authentication_policy.form.save_success'));
      onSaved();
    } catch {
      message.error(t('pages.authn.authentication_policy.form.save_failed'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <ProCard
      title={
        policy
          ? t('pages.authn.authentication_policy.title.edit')
          : t('pages.authn.authentication_policy.title.create')
      }
      extra={<Button onClick={onCancel}>{t('pages.authn.authentication_policy.back')}</Button>}
    >
      <Spin spinning={loading}>
        <Form<AuthenticationPolicyFormValues>
          form={form}
          layout="horizontal"
          labelAlign="left"
          requiredMark={false}
          {...POLICY_FORM_LAYOUT}
          initialValues={INITIAL_POLICY_FORM_VALUES}
          onValuesChange={(changed: Partial<AuthenticationPolicyFormValues>) => {
            if (changed.effect === 'DENY') {
              form.setFieldsValue({ requireMfa: false, mfaMethods: [] });
            }
            if (changed.requireMfa === false) {
              form.setFieldValue('mfaMethods', []);
            }
          }}
          onFinish={(values) => void handleFinish(values)}
        >
          <Form.Item
            label={t('pages.authn.authentication_policy.form.name')}
            name="name"
            rules={[
              {
                required: true,
                message: t('pages.authn.authentication_policy.form.name.required')
              }
            ]}
          >
            <Input
              placeholder={t('pages.authn.authentication_policy.form.name.placeholder')}
              autoComplete="off"
            />
          </Form.Item>
          <Form.Item
            label={t('pages.authn.authentication_policy.form.description')}
            name="description"
          >
            <Input.TextArea
              rows={2}
              placeholder={t('pages.authn.authentication_policy.form.description.placeholder')}
            />
          </Form.Item>
          <Form.Item
            label={t('pages.authn.authentication_policy.form.priority')}
            name="priority"
            tooltip={t('pages.authn.authentication_policy.form.priority.tooltip')}
            rules={[
              {
                required: true,
                message: t('pages.authn.authentication_policy.form.priority.required')
              }
            ]}
          >
            <InputNumber min={0} precision={0} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item
            label={t('pages.authn.authentication_policy.form.user_scope')}
            required
            extra={t('pages.authn.authentication_policy.form.user_scope.help')}
          >
            <Form.Item
              name="userScope"
              style={{ marginBottom: 0 }}
              rules={[
                {
                  required: true,
                  message: t('pages.authn.authentication_policy.form.user_scope.required')
                }
              ]}
            >
              <Radio.Group
                options={[
                  {
                    value: 'ALL_USERS',
                    label: t('pages.authn.authentication_policy.columns.user_scope.all_users')
                  },
                  {
                    value: 'CUSTOM',
                    label: t('pages.authn.authentication_policy.form.user_scope.custom')
                  }
                ]}
              />
            </Form.Item>
            {userScope === 'CUSTOM' && (
              <>
                <div className={styles.softPanel}>
                  <Form.List name="subjects">
                    {(fields, { add, remove }) => (
                      <>
                        {fields.map((field) => (
                          <SubjectRow
                            key={field.key}
                            form={form}
                            index={field.name}
                            onRemove={() => remove(field.name)}
                          />
                        ))}
                        <Button
                          type="dashed"
                          icon={<PlusOutlined />}
                          block
                          onClick={() => add({ subjectType: 'USER', subjectIds: [] })}
                        >
                          {t('pages.authn.authentication_policy.form.add_subject')}
                        </Button>
                      </>
                    )}
                  </Form.List>
                </div>
              </>
            )}
          </Form.Item>

          <Form.Item
            name="excludedUserIds"
            label={t('pages.authn.authentication_policy.form.excluded_users')}
            extra={t('pages.authn.authentication_policy.form.excluded_users.help')}
          >
            <UserSelect
              searchUsers={searchPolicyUsers}
              fetchUsersByIds={fetchPolicyUsersByIds}
              mode="multiple"
              placeholder={t(
                'pages.authn.authentication_policy.form.excluded_users.placeholder'
              )}
            />
          </Form.Item>

          <Divider className={styles.divider} />

          <Form.Item
            label={t('pages.authn.authentication_policy.form.time_scope')}
            required
            extra={t('pages.authn.authentication_policy.form.time_scope.help')}
          >
            <Form.Item
              name="timeScope"
              style={{ marginBottom: 0 }}
              rules={[
                {
                  required: true,
                  message: t('pages.authn.authentication_policy.form.time_scope.required')
                }
              ]}
            >
              <Radio.Group
                options={[
                  {
                    value: 'UNLIMITED',
                    label: t('pages.authn.authentication_policy.columns.time_scope.unlimited')
                  },
                  {
                    value: 'CUSTOM',
                    label: t('pages.authn.authentication_policy.form.time_scope.custom')
                  }
                ]}
              />
            </Form.Item>
            {timeScope === 'CUSTOM' && (
              <div className={styles.softPanel}>
                <Form.Item
                  name="timeRange"
                  style={{ marginBottom: 0 }}
                  rules={[
                    {
                      required: true,
                      message: t('pages.authn.authentication_policy.form.time_range.required')
                    },
                    {
                      validator: (_, value?: [Dayjs, Dayjs]) => {
                        if (!value) {
                          return Promise.resolve();
                        }
                        return value[0].isBefore(value[1])
                          ? Promise.resolve()
                          : Promise.reject(
                              new Error(
                                t('pages.authn.authentication_policy.form.time_range.invalid')
                              )
                            );
                      }
                    }
                  ]}
                >
                  <DatePicker.RangePicker
                    showTime
                    style={{ width: '100%' }}
                    placeholder={[t('app.start_time'), t('app.end_time')]}
                  />
                </Form.Item>
              </div>
            )}
          </Form.Item>

          <Divider className={styles.divider} />

          <Form.Item
            label={t('pages.authn.authentication_policy.form.region_scope')}
            required
            extra={t('pages.authn.authentication_policy.form.region_codes.help')}
          >
            <Form.Item
              name="regionScope"
              style={{ marginBottom: 0 }}
              rules={[
                {
                  required: true,
                  message: t('pages.authn.authentication_policy.form.region_scope.required')
                }
              ]}
            >
              <Radio.Group
                options={[
                  {
                    value: 'UNLIMITED',
                    label: t('pages.authn.authentication_policy.columns.region_scope.unlimited')
                  },
                  {
                    value: 'INSIDE',
                    label: t('pages.authn.authentication_policy.form.region_scope.inside')
                  },
                  {
                    value: 'OUTSIDE',
                    label: t('pages.authn.authentication_policy.form.region_scope.outside')
                  }
                ]}
              />
            </Form.Item>
            {regionScope !== 'UNLIMITED' && (
              <div className={styles.softPanel}>
                <Form.Item
                  name="regionCodes"
                  style={{ marginBottom: 0 }}
                  rules={[
                    {
                      required: true,
                      message: t('pages.authn.authentication_policy.form.region_codes.required')
                    }
                  ]}
                >
                  <Select
                    mode="multiple"
                    maxCount={20}
                    placeholder={t('pages.authn.authentication_policy.form.region_codes.placeholder')}
                    options={regions.map((region) => ({
                      value: region.code,
                      label: region.name
                    }))}
                  />
                </Form.Item>
                <div className={styles.regionFooter}>
                  <Typography.Text type="secondary">
                    {t('pages.authn.authentication_policy.form.region_codes.manage_prefix')}
                    <Typography.Link onClick={() => history.push(REGION_MANAGEMENT_PATH)}>
                      {t('pages.authn.authentication_policy.form.region_codes.manage_link')}
                    </Typography.Link>
                    {t('pages.authn.authentication_policy.form.region_codes.manage_suffix')}
                  </Typography.Text>
                  <Typography.Text type="secondary">
                    {t('pages.authn.authentication_policy.form.region_codes.limit')}
                  </Typography.Text>
                </div>
              </div>
            )}
          </Form.Item>

          <Divider className={styles.divider} />

          <Form.Item
            label={t('pages.authn.authentication_policy.form.mfa')}
            required
            extra={t('pages.authn.authentication_policy.form.require_mfa.help')}
          >
            <Form.Item name="requireMfa" valuePropName="checked" noStyle>
              <Switch disabled={effect === 'DENY'} />
            </Form.Item>
            {requireMfa && (
              <div className={styles.softPanel}>
                <Radio.Group value="always">
                  <Radio value="always">
                    {t('pages.authn.authentication_policy.form.mfa.always')}
                  </Radio>
                  <Radio value="smart" disabled>
                    {t('pages.authn.authentication_policy.form.mfa.smart')}
                  </Radio>
                </Radio.Group>
                <div className={styles.mfaHelp}>
                  <Typography.Text type="secondary">
                    {t('pages.authn.authentication_policy.form.mfa.always.help')}
                  </Typography.Text>
                  <Typography.Text type="secondary">
                    {t('pages.authn.authentication_policy.form.mfa.smart.help')}
                  </Typography.Text>
                </div>
                <Form.Item
                  name="mfaMethods"
                  label={t('pages.authn.authentication_policy.form.mfa_methods')}
                  extra={t('pages.authn.authentication_policy.form.mfa_methods.help')}
                  style={{ marginBottom: 0, marginTop: 16 }}
                >
                  <Checkbox.Group
                    options={POLICY_MFA_METHODS.map((method) => ({
                      value: method,
                      label: t(
                        `pages.authn.authentication_policy.form.mfa_methods.${method.toLowerCase()}`
                      )
                    }))}
                  />
                </Form.Item>
              </div>
            )}
          </Form.Item>

          <Divider className={styles.divider} />

          <Form.Item
            name="effect"
            label={t('pages.authn.authentication_policy.form.effect')}
            extra={t('pages.authn.authentication_policy.form.effect.tooltip')}
            rules={[
              {
                required: true,
                message: t('pages.authn.authentication_policy.form.effect.required')
              }
            ]}
          >
            <Radio.Group
              options={[
                {
                  value: 'ALLOW',
                  label: t('pages.authn.authentication_policy.form.effect.allow')
                },
                {
                  value: 'DENY',
                  label: t('pages.authn.authentication_policy.form.effect.deny')
                }
              ]}
            />
          </Form.Item>

          <FooterToolbar>
            <Button onClick={onCancel}>
              {t('pages.authn.authentication_policy.form.cancel')}
            </Button>
            <Button type="primary" loading={saving} onClick={() => form.submit()}>
              {t('pages.authn.authentication_policy.form.submit')}
            </Button>
          </FooterToolbar>
        </Form>
      </Spin>
    </ProCard>
  );
};

export default PolicyForm;
