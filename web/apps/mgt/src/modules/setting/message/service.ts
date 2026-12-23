import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  EmailCustomTemplateSaveParam,
  EmailProviderConfigResult,
  EmailTemplateListResult,
  EmailTemplateResult,
  MailProviderSaveParam,
  MgtSmsProviderSendSmsSmsTypeEnum,
  MgtSmsTemplateGetSmsTemplateListLanguageEnum,
  SmsProviderConfigResult,
  SmsProviderSaveParam,
  SmsTemplateListResult
} from '@brainid/api-client';

export async function getMailTemplateList(): Promise<EmailTemplateListResult[]> {
  const { data } = await apiClient.emailTemplate.mgtMailTemplateGetEmailTemplateList();
  return data.success && Array.isArray(data.result) ? data.result : [];
}

export async function getMailTemplate(type: string): Promise<EmailTemplateResult | undefined> {
  const { data } = await apiClient.emailTemplate.mgtMailTemplateGetEmailTemplate({ type });
  return data.success ? data.result : undefined;
}

export async function getSmsTemplateList(language: string): Promise<SmsTemplateListResult[]> {
  const { data } = await apiClient.smsTemplate.mgtSmsTemplateGetSmsTemplateList({
    language: language as MgtSmsTemplateGetSmsTemplateListLanguageEnum
  });
  return data.success && Array.isArray(data.result) ? data.result : [];
}

export async function disableCustomTemplate(type: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.emailTemplate.mgtMailTemplateDisableCustomEmailTemplate({ type });
  return data;
}

export async function saveMailTemplate(
  type: string,
  params: EmailCustomTemplateSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.emailTemplate.mgtMailTemplateSaveCustomEmailTemplate({
    type,
    emailCustomTemplateSaveParam: params
  });
  return data;
}

export async function disableMailProvider(): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.mailProvider.mgtMailProviderDisableMailProvider();
  return data;
}

export async function getMailProviderConfig(): Promise<EmailProviderConfigResult | undefined> {
  const { data } = await apiClient.mailProvider.mgtMailProviderGetEmailProviderConfig();
  return data.success ? data.result : undefined;
}

export async function saveMailProvider(
  params: MailProviderSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.mailProvider.mgtMailProviderSaveEmailProviderConfig({
    mailProviderSaveParam: params
  });
  return data;
}

export async function saveSmsProviderConfig(
  params: SmsProviderSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.smsProvider.mgtSmsProviderSaveSmsProviderConfig({
    smsProviderSaveParam: params
  });
  return data;
}

export async function disableSmsProvider(): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.smsProvider.mgtSmsProviderDisableSmsProvider();
  return data;
}

export async function getSmsProviderConfig(): Promise<SmsProviderConfigResult | undefined> {
  const { data } = await apiClient.smsProvider.mgtSmsProviderGetSmsProviderConfig();
  return data.success ? data.result : undefined;
}

export async function smsTest(receiver: string, smsType: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.smsProvider.mgtSmsProviderSendSms({
    receiver,
    smsType: smsType as MgtSmsProviderSendSmsSmsTypeEnum
  });
  return data;
}
