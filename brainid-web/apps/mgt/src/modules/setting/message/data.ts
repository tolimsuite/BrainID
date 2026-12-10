import type { EmailTemplateListResult, SmsTemplateListResult } from '@brainid/api-client';

export type EmailTemplateList = EmailTemplateListResult;

export type SmsTemplateList = SmsTemplateListResult;

export interface SmsTemplateRow extends SmsTemplateListResult {
  code?: string;
}
