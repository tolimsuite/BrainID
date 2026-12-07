import type { EmailSender } from '@brainid/api-client';

export const PROTOCOL_OPTIONS = ['smtp', 'smtps'];
export const ENCODING_OPTIONS = ['utf-8', 'GBK', 'GB2312'];

export type SelectOption = { value: string; label: string };

export type EmailSettingsForm = {
  smtpHost: string;
  port: string;
  sslSwitch: boolean;
  protocol: string;
  encoding: string;
  account: string;
  credentials: string;
  sender: string;
  status: string;
  description: string;
};

export function emptyEmailSettingsForm(): EmailSettingsForm {
  return {
    smtpHost: '',
    port: '465',
    sslSwitch: true,
    protocol: 'smtp',
    encoding: 'utf-8',
    account: '',
    credentials: '',
    sender: '',
    status: '1',
    description: ''
  };
}

export function toEmailSettingsForm(sender: EmailSender): EmailSettingsForm {
  return {
    smtpHost: sender.smtpHost ?? '',
    port: String(sender.port ?? 465),
    sslSwitch: sender.sslSwitch === 1,
    protocol: sender.protocol || 'smtp',
    encoding: sender.encoding || 'utf-8',
    account: sender.account ?? '',
    credentials: sender.credentials ?? '',
    sender: sender.sender ?? '',
    status: String(sender.status === 0 ? 0 : 1),
    description: sender.description ?? ''
  };
}

export function withCurrentOption(options: readonly string[], current: string): string[] {
  const values = [...options];
  if (current && !values.includes(current)) {
    values.push(current);
  }
  return values;
}

export function emailSelectItems(values: string[]): SelectOption[] {
  return values.map((value) => ({ value, label: value }));
}

export function buildEmailSenderRequest(
  form: EmailSettingsForm,
  translate: (key: string) => string
): EmailSender {
  const smtpHost = form.smtpHost.trim();
  if (!smtpHost) {
    throw new Error(translate('emailSettings.form.smtpHostRequired'));
  }
  const port = Number(form.port);
  if (!Number.isFinite(port) || port <= 0 || port > 65535) {
    throw new Error(translate('emailSettings.form.portInvalid'));
  }
  const account = form.account.trim();
  if (!account) {
    throw new Error(translate('emailSettings.form.accountRequired'));
  }
  const credentials = form.credentials.trim();
  if (!credentials) {
    throw new Error(translate('emailSettings.form.credentialsRequired'));
  }
  const sender = form.sender.trim();
  if (!sender) {
    throw new Error(translate('emailSettings.form.senderRequired'));
  }

  return {
    smtpHost,
    port: Math.round(port),
    sslSwitch: form.sslSwitch ? 1 : 0,
    protocol: form.protocol,
    encoding: form.encoding,
    account,
    credentials,
    sender,
    status: Number(form.status),
    description: form.description.trim() || undefined
  };
}
