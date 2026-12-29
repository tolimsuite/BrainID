import { CameraOutlined, LoadingOutlined } from '@ant-design/icons';
import { ProForm, ProFormText } from '@ant-design/pro-components';
import type { CurrentUserResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { Stagger, StaggerItem } from '@brainid/site-motion';
import { Avatar, Button, Col, Form, Row, Skeleton, Spin, Upload, message } from 'antd';
import { createStyles } from 'antd-style';
import ImgCrop from 'antd-img-crop';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { changeBaseInfo, uploadAvatar } from '../requests';

export interface BaseViewProps {
  user?: CurrentUserResult;
  onRefresh?: () => Promise<unknown>;
}

const FORM_ITEM_LAYOUT = {
  labelCol: {
    span: 5
  },
  wrapperCol: {
    span: 19
  }
};

const useStyles = createStyles(({ token, css }) => ({
  base: css({
    display: 'flex',
    gap: 48,
    paddingTop: 12,
    [`@media screen and (max-width: ${token.screenMD}px)`]: {
      flexDirection: 'column-reverse',
      alignItems: 'center'
    }
  }),
  left: css({
    flex: '1 1 auto',
    maxWidth: 448,
    minWidth: 224
  }),
  right: css({
    flex: '0 0 auto',
    width: 144,
    [`@media screen and (max-width: ${token.screenMD}px)`]: {
      display: 'flex',
      flexDirection: 'column',
      alignItems: 'center',
      padding: 20
    }
  }),
  avatarTitle: css({
    height: 22,
    marginBottom: 8,
    color: token.colorTextHeading,
    fontSize: token.fontSize,
    lineHeight: '22px',
    [`@media screen and (max-width: ${token.screenMD}px)`]: {
      display: 'none'
    }
  }),
  avatarUploader: css({
    position: 'relative',
    display: 'inline-block',
    width: 144,
    height: 144,
    borderRadius: '50%',
    cursor: 'pointer',
    '&:hover > div:last-child': {
      opacity: 1
    }
  }),
  avatarName: css({
    verticalAlign: 'middle',
    backgroundColor: `${token.colorPrimaryBg} !important`,
    color: `${token.colorPrimaryText} !important`
  }),
  avatarMask: css({
    position: 'absolute',
    inset: 0,
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: '50%',
    backgroundColor: 'rgba(0, 0, 0, 0.45)',
    color: '#fff',
    fontSize: 24,
    opacity: 0,
    pointerEvents: 'none',
    transition: 'opacity 0.2s'
  })
}));

export const BaseView = ({ user, onRefresh }: BaseViewProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const [form] = Form.useForm();
  const [submitLoading, setSubmitLoading] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [avatarURL, setAvatarURL] = useState<string | undefined>(user?.avatar);
  const [avatarUploaded, setAvatarUploaded] = useState(false);

  if (!user) {
    return <Skeleton active paragraph={{ rows: 8 }} />;
  }

  const name = user.fullName || user.username;

  const beforeUpload = (file: File): boolean => {
    if (file.type !== 'image/jpeg' && file.type !== 'image/png') {
      message.error(t('page.account.base.avatar_type_error'));
      return false;
    }
    if (file.size / 1024 / 1024 >= 2) {
      message.error(t('page.account.base.avatar_size_error'));
      return false;
    }
    return true;
  };

  const handleFinish = async (values: Record<string, string>): Promise<void> => {
    try {
      const result = await changeBaseInfo({
        fullName: values.fullName,
        nickName: values.nickName,
        avatar: avatarUploaded ? avatarURL : undefined
      });
      if (result.success) {
        message.success(t('app.update_success'));
        void onRefresh?.().catch(() => undefined);
      } else {
        message.error(result.message ?? t('app.update_failed'));
      }
    } catch {
      message.error(t('app.update_failed'));
    }
  };

  return (
    <Stagger className={styles.base}>
      <StaggerItem className={styles.left}>
        <Spin spinning={submitLoading}>
          <ProForm
            layout="horizontal"
            labelAlign="left"
            {...FORM_ITEM_LAYOUT}
            submitter={false}
            initialValues={{
              username: user.username,
              email: user.email,
              phone: user.phone,
              fullName: user.fullName,
              nickName: user.nickName
            }}
            requiredMark={false}
            form={form}
          >
            <ProFormText
              width="md"
              name="username"
              label={t('page.account.base.form.username')}
              fieldProps={{ readOnly: true, variant: 'filled' }}
            />
            <ProFormText
              width="md"
              name="email"
              label={t('page.account.base.form.email')}
              fieldProps={{ readOnly: true, variant: 'filled' }}
            />
            <ProFormText
              width="md"
              name="phone"
              label={t('page.account.base.form.phone')}
              fieldProps={{ readOnly: true, variant: 'filled' }}
            />
            <ProFormText
              width="md"
              name="fullName"
              label={t('page.account.base.form.full_name')}
              allowClear={false}
            />
            <ProFormText
              width="md"
              name="nickName"
              label={t('page.account.base.form.nick_name')}
              allowClear={false}
            />
          </ProForm>
        </Spin>
        <Row>
          <Col offset={5} />
          <Col span={19}>
            <Button
              type="primary"
              loading={submitLoading}
              onClick={async () => {
                const values = await form.validateFields();
                setSubmitLoading(true);
                await handleFinish(values as Record<string, string>).finally(() => {
                  setSubmitLoading(false);
                });
              }}
            >
              {t('app.save')}
            </Button>
          </Col>
        </Row>
      </StaggerItem>
      <StaggerItem className={styles.right}>
        <div className={styles.avatarTitle}>{t('page.account.base.avatar_title')}</div>
        <ImgCrop
          rotationSlider
          aspectSlider
          modalOk={t('app.confirm')}
          modalCancel={t('app.cancel')}
        >
          <Upload
            name="file"
            showUploadList={false}
            accept="image/png, image/jpeg"
            beforeUpload={beforeUpload}
            customRequest={async (files) => {
              if (!files.file) {
                return;
              }
              setUploading(true);
              try {
                const url = await uploadAvatar(files.file as File);
                if (url) {
                  setAvatarURL(url);
                  setAvatarUploaded(true);
                } else {
                  message.error(t('app.update_failed'));
                }
              } catch (error) {
                const apiMessage = (
                  error as { response?: { data?: { message?: string } } }
                )?.response?.data?.message;
                message.error(apiMessage ?? t('app.update_failed'));
              } finally {
                setUploading(false);
              }
            }}
          >
            <div className={styles.avatarUploader}>
              {avatarURL ? (
                <Avatar alt="avatar" shape="circle" size={144} src={avatarURL} />
              ) : (
                <Avatar shape="circle" className={styles.avatarName} size={144}>
                  {name?.substring(0, 1)}
                </Avatar>
              )}
              <div className={styles.avatarMask}>
                {uploading ? <LoadingOutlined /> : <CameraOutlined />}
              </div>
            </div>
          </Upload>
        </ImgCrop>
      </StaggerItem>
    </Stagger>
  );
};

export default BaseView;
