import { useTranslation } from '@brainid/site-i18n/react';
import type { ProFormInstance } from '@ant-design/pro-components';
import { ProFormText } from '@ant-design/pro-components';
import { App, Button } from 'antd';
import type { RefObject } from 'react';
import { useCallback, useImperativeHandle } from 'react';
import type React from 'react';

import { BASIC_CONFIG_FROM_PARAM } from '../../constant';
import { isUnchangedSecret } from '@/utils/secret';
import type { BasicConfigInstance } from './index';
import { IdentitySourceProvider } from '../../../identity-source-list/constant';

export interface DingTalkConfigProps {
  configured: boolean;
  canManage?: boolean;
  onConfigValidator: (
    config: Record<string, string>
  ) => Promise<boolean> | void;
  basicConfigRef: RefObject<BasicConfigInstance | undefined>;
  formRef?: React.RefObject<ProFormInstance | undefined>;
}

export const DingTalkConfig = ({
  configured = false,
  canManage = false,
  onConfigValidator,
  formRef,
  basicConfigRef
}: DingTalkConfigProps): React.ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();

  const configValidator = useCallback(async (): Promise<boolean> => {
    const current = formRef?.current;
    try {
      if (
        configured &&
        isUnchangedSecret(current?.getFieldValue(BASIC_CONFIG_FROM_PARAM.appSecret))
      ) {
        return true;
      }
      await current?.validateFields([
        BASIC_CONFIG_FROM_PARAM.corpId,
        BASIC_CONFIG_FROM_PARAM.appKey,
        BASIC_CONFIG_FROM_PARAM.appSecret
      ]);
      const result = await onConfigValidator({
        provider: IdentitySourceProvider.dingtalk,
        corpId: current?.getFieldValue(BASIC_CONFIG_FROM_PARAM.corpId),
        appKey: current?.getFieldValue(BASIC_CONFIG_FROM_PARAM.appKey),
        appSecret: current?.getFieldValue(BASIC_CONFIG_FROM_PARAM.appSecret)
      });
      if (!result) {
        const error = t('pages.account.identity_source_detail.common.test_fail');
        current?.setFields([
          { name: BASIC_CONFIG_FROM_PARAM.corpId, errors: [error] },
          { name: BASIC_CONFIG_FROM_PARAM.appKey, errors: [error] },
          { name: BASIC_CONFIG_FROM_PARAM.appSecret, errors: [error] }
        ]);
        return false;
      }
      message.success(t('pages.account.identity_source_detail.common.test_succeed'));
      return true;
    } catch {
      return false;
    }
  }, [formRef, onConfigValidator, message, t]);

  useImperativeHandle(
    basicConfigRef,
    () => {
      return { configValidator };
    },
    [configValidator]
  );

  return (
    <>
      <ProFormText
        name={BASIC_CONFIG_FROM_PARAM.corpId}
        label={t('pages.account.identity_source_detail.basic_config.ding_talk.corp_id')}
        placeholder={t(
          'pages.account.identity_source_detail.basic_config.ding_talk.corp_id.placeholder'
        )}
        extra={t('pages.account.identity_source_detail.basic_config.ding_talk.corp_id.extra')}
      />
      <ProFormText
        name={BASIC_CONFIG_FROM_PARAM.appKey}
        label={t('pages.account.identity_source_detail.basic_config.ding_talk.app_key')}
        placeholder={t(
          'pages.account.identity_source_detail.basic_config.ding_talk.app_key.placeholder'
        )}
        extra={t('pages.account.identity_source_detail.basic_config.ding_talk.app_key.extra')}
        rules={[
          {
            required: true,
            message: t(
              'pages.account.identity_source_detail.basic_config.ding_talk.app_key.rule.0.message'
            )
          }
        ]}
      />
      <ProFormText.Password
        name={BASIC_CONFIG_FROM_PARAM.appSecret}
        label={t('pages.account.identity_source_detail.common.app_secret')}
        placeholder={
          configured
            ? t('common.secret.stored_placeholder')
            : t('pages.account.identity_source_detail.common.app_secret.placeholder')
        }
        extra={t('pages.account.identity_source_detail.basic_config.ding_talk.app_secret.extra')}
        fieldProps={{ autoComplete: 'new-password' }}
        rules={
          configured
            ? []
            : [
                {
                  required: true,
                  message: t(
                    'pages.account.identity_source_detail.common.app_secret.rule.0.message'
                  )
                }
              ]
        }
        addonWarpStyle={{ flexWrap: 'nowrap' }}
        addonAfter={
          canManage ? (
            <Button type="default" onClick={configValidator}>
              {t('pages.account.identity_source_detail.common.test_connect')}
            </Button>
          ) : undefined
        }
      />
      <ProFormText.Password
        name={['basicConfig', 'aesKey']}
        label={t('pages.account.identity_source_detail.basic_config.ding_talk.aes_key')}
        extra={t('pages.account.identity_source_detail.basic_config.ding_talk.aes_key.extra')}
        fieldProps={{ autoComplete: 'new-password' }}
      />
      <ProFormText.Password
        name={['basicConfig', 'token']}
        label={t('pages.account.identity_source_detail.basic_config.ding_talk.token')}
        extra={t('pages.account.identity_source_detail.basic_config.ding_talk.token.extra')}
        fieldProps={{ autoComplete: 'new-password' }}
      />
    </>
  );
};

export default DingTalkConfig;
