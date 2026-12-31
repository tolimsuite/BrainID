import { useTranslation } from '@brainid/site-i18n/react';
import { App, Button, Drawer, Form, Input, Spin, Switch } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import { disableCustomTemplate, getMailTemplate, saveMailTemplate } from '../../service';
import MailTemplateBrowse from './mail-template-browse';

interface MailTemplateConfigFormValues {
  custom?: boolean;
  sender?: string;
  subject?: string;
}

export interface MailTemplateConfigProps {
  title?: ReactNode;
  type: string;
  visible: boolean;
  onClose: () => void;
  onSubmit?: () => void;
}

export const MailTemplateConfig = ({
  visible,
  type,
  title,
  onClose,
  onSubmit
}: MailTemplateConfigProps): ReactElement => {
  const t = useTranslation();
  const [form] = Form.useForm<MailTemplateConfigFormValues>();
  const { message } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('setting:manage');
  const [browseVisible, setBrowseVisible] = useState(false);
  const [loading, setLoading] = useState(false);
  const [submitLoading, setSubmitLoading] = useState(false);
  const [content, setContent] = useState('');
  const [custom, setCustom] = useState(false);

  useEffect(() => {
    if (visible && type) {
      setLoading(true);
      void getMailTemplate(type)
        .then((result) => {
          if (result) {
            form.setFieldsValue({
              custom: result.custom,
              sender: result.sender,
              subject: result.subject
            });
            setCustom(Boolean(result.custom));
            setContent(result.content ?? '');
          }
        })
        .catch(() => undefined)
        .finally(() => setLoading(false));
    }

    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [type, visible]);

  const onCancel = (): void => {
    onClose();
    setSubmitLoading(false);
    form.resetFields();
  };

  return (
    <>
      <Drawer
        onClose={onCancel}
        destroyOnHidden
        width="600px"
        title={title}
        placement="right"
        closable
        open={visible}
        footer={
          <div style={{ textAlign: 'right' }}>
            <Button
              onClick={() => {
                setBrowseVisible(true);
              }}
              style={{ marginRight: 8 }}
            >
              {t('app.preview')}
            </Button>
            {canManage && custom && (
              <Button
                loading={submitLoading}
                onClick={() => {
                  form.submit();
                }}
                type="primary"
              >
                {t('app.save')}
              </Button>
            )}
          </div>
        }
      >
        <Form
          form={form}
          scrollToFirstError
          requiredMark
          disabled={!canManage}
          onFinish={async (values) => {
            setSubmitLoading(true);
            try {
              const { success } = await saveMailTemplate(type, {
                content,
                sender: values.sender as string,
                subject: values.subject as string
              });
              if (success) {
                message.success(t('app.save_success'));
                onCancel();
                onSubmit?.();
              }
            } catch {

            } finally {
              setSubmitLoading(false);
            }
          }}
          layout="vertical"
        >
          <Spin spinning={loading} size="large">
            <Form.Item
              label={t('pages.setting.message.mail_template_config.from.custom')}
              name="custom"
              valuePropName="checked"
              extra={t('pages.setting.message.mail_template_config.from.custom.extra')}
            >
              <Switch
                disabled={!canManage}
                onChange={async (checked) => {
                  if (!canManage) {
                    return;
                  }
                  setLoading(true);
                  if (!checked) {
                    const { success } = await disableCustomTemplate(type).finally(() => {
                      setLoading(false);
                    });
                    if (success) {
                      setCustom(checked);
                    }
                    return;
                  }
                  setCustom(checked);
                  setLoading(false);
                }}
              />
            </Form.Item>
            {custom && (
              <>
                <Form.Item
                  label={t('pages.setting.message.mail_template_config.from.sender')}
                  name="sender"
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.setting.message.mail_template_config.from.sender.placeholder'
                      )
                    }
                  ]}
                  extra={t('pages.setting.message.mail_template_config.from.sender.extra')}
                >
                  <Input
                    autoComplete="off"
                    placeholder={t(
                      'pages.setting.message.mail_template_config.from.sender.placeholder'
                    )}
                  />
                </Form.Item>
                <Form.Item
                  label={t('pages.setting.message.mail_template_config.from.subject')}
                  name="subject"
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.setting.message.mail_template_config.from.subject.placeholder'
                      )
                    }
                  ]}
                  extra={t('pages.setting.message.mail_template_config.from.subject.extra')}
                >
                  <Input
                    autoComplete="off"
                    placeholder={t(
                      'pages.setting.message.mail_template_config.from.subject.placeholder'
                    )}
                  />
                </Form.Item>
                {!loading && (
                  <Form.Item
                    label={t('pages.setting.message.mail_template_config.from.content')}
                  >
                    <Input.TextArea
                      rows={14}
                      value={content}
                      onChange={(event) => {
                        setContent(event.target.value);
                      }}
                      placeholder={t(
                        'pages.setting.message.mail_template_config.from.content.placeholder'
                      )}
                      style={{ fontFamily: 'monospace' }}
                    />
                  </Form.Item>
                )}
              </>
            )}
          </Spin>
        </Form>
      </Drawer>
      <MailTemplateBrowse
        content={content}
        title={title}
        visible={browseVisible}
        onCancel={() => {
          setBrowseVisible(false);
        }}
      />
    </>
  );
};

export default MailTemplateConfig;
