export default {
  'pages.setting.message.desc':
    'Message service settings cover the mail service and the SMS service. The mail service delivers messages to email addresses and needs the SMTP server address, port, username and password. The SMS service delivers messages as text messages and needs the API endpoint, account and password of the SMS provider.',
  'pages.setting.message.mail': 'Mail service',
  'pages.setting.message.sms': 'SMS service',
  'pages.setting.message.sms_template': 'Mail templates',
  'pages.setting.message.mail_provider': 'Mail provider',
  'pages.setting.message.send_language': 'Send language',
  'pages.setting.message.language.zh': 'Chinese',
  'pages.setting.message.language.en': 'English',
  'pages.setting.message.mail_provider.form.content':
    'The mail service will be unavailable after this feature is turned off. Are you sure?',
  'pages.setting.message.mail_provider.form.label': 'Enable mail service',
  'pages.setting.message.mail_provider.provider': 'Provider',
  'pages.setting.message.mail_provider.provider.username': 'Username',
  'pages.setting.message.mail_provider.provider.username.placeholder': 'Enter the username',
  'pages.setting.message.mail_provider.provider.sender_mailbox': 'Sender mailbox',
  'pages.setting.message.mail_provider.provider.sender_mailbox.placeholder':
    'Enter the sender mailbox',
  'pages.setting.message.mail_provider.provider.sender_mailbox.rule.rule.0.message':
    'Enter a valid sender mailbox',
  'pages.setting.message.mail_provider.provider.secret': 'Password',
  'pages.setting.message.mail_provider.provider.secret.placeholder': 'Enter the password',
  'pages.setting.message.mail_provider.provider.customize': 'Custom',
  'pages.setting.message.mail_provider.provider.customize.smtp_url': 'SMTP address',
  'pages.setting.message.mail_provider.provider.customize.smtp_url.placeholder':
    'Enter the SMTP address',
  'pages.setting.message.mail_provider.provider.customize.port': 'Port',
  'pages.setting.message.mail_provider.provider.customize.port_rule_0.placeholder':
    'Enter the port',
  'pages.setting.message.mail_provider.provider.customize.safety_type': 'Security',
  'pages.setting.message.mail_provider.provider.customize.safety_type.none': 'None',
  'pages.setting.message.mail_provider.provider.customize.safety_type.ssl': 'SSL',
  'pages.setting.message.mail_provider.provider.aliyun': 'Alibaba Cloud Mail',
  'pages.setting.message.mail_provider.provider.tencent': 'Tencent Cloud Mail',
  'pages.setting.message.mail_provider.provider.net_ease': 'NetEase Mail',
  'pages.setting.message.mail_template': 'Mail template',
  'pages.setting.message.mail_template.sub_title': 'Custom',
  'pages.setting.message.mail_template_config': 'Configure',
  'pages.setting.message.mail_template_config.from.custom': 'Custom mail',
  'pages.setting.message.mail_template_config.from.custom.extra':
    'When enabled, you can customize the welcome mail, password verification and account registration verification contents. The changes take effect after saving. When disabled, the system uses the default templates.',
  'pages.setting.message.mail_template_config.from.sender': 'Sender',
  'pages.setting.message.mail_template_config.from.sender.placeholder': 'Enter the mail sender',
  'pages.setting.message.mail_template_config.from.sender.extra':
    'You can include the following variables: ${client_name}, ${time}, ${user_email}, ${client_description}, ${password}. For example: ${client_name} <support@yourcompany.com>. ${password} is the password after a successful registration; for security reasons it is never stored in plain text and is only delivered once by mail during the initial registration.',
  'pages.setting.message.mail_template_config.from.subject': 'Subject',
  'pages.setting.message.mail_template_config.from.subject.placeholder':
    'Enter the mail subject',
  'pages.setting.message.mail_template_config.from.subject.extra':
    'You can include the following variables: ${client_name}, ${time}, ${client_description}, ${user_email}. For example: Welcome to ${client_name}!',
  'pages.setting.message.mail_template_config.from.content': 'Content',
  'pages.setting.message.mail_template_config.from.content.placeholder':
    'Enter the mail content',
  'pages.setting.message.mail_template.actions.browse': 'Browse',
  'pages.setting.message.sms_provider': 'SMS service',
  'pages.setting.message.sms_provider.form.switch.content':
    'The SMS service will be unavailable after this feature is turned off. Are you sure?',
  'pages.setting.message.sms_provider.provider': 'Provider',
  'pages.setting.message.sms_provider.provider.aliyun': 'Alibaba Cloud',
  'pages.setting.message.sms_provider.provider.aliyun.access_key_id.placeholder':
    'Enter the Alibaba Cloud AccessKey ID',
  'pages.setting.message.sms_provider.provider.aliyun.access_key_id.rule.0.message':
    'Alibaba Cloud AccessKey ID is required',
  'pages.setting.message.sms_provider.provider.aliyun.access_key_secret.placeholder':
    'Enter the Alibaba Cloud AccessKey Secret',
  'pages.setting.message.sms_provider.provider.aliyun.access_key_secret.rule.0.message':
    'Alibaba Cloud AccessKey Secret is required',
  'pages.setting.message.sms_provider.provider.aliyun.sign_name': 'SMS signature',
  'pages.setting.message.sms_provider.provider.aliyun.sign_name.placeholder':
    'Enter the Alibaba Cloud SMS signature',
  'pages.setting.message.sms_provider.provider.aliyun.sign_name.rule.0.message':
    'Alibaba Cloud SMS signature is required',
  'pages.setting.message.sms_provider.provider.tencent': 'Tencent Cloud',
  'pages.setting.message.sms_provider.provider.tencent.region': 'Region',
  'pages.setting.message.sms_provider.provider.tencent.region.placeholder': 'Select the region',
  'pages.setting.message.sms_provider.provider.tencent.region.rule.0.message':
    'Tencent Cloud region is required',
  'pages.setting.message.sms_provider.provider.tencent.region.beijing': 'North China (Beijing)',
  'pages.setting.message.sms_provider.provider.tencent.region.guangzhou':
    'South China (Guangzhou)',
  'pages.setting.message.sms_provider.provider.tencent.region.nanjing': 'East China (Nanjing)',
  'pages.setting.message.sms_provider.provider.tencent.secret_id.placeholder':
    'Enter the Tencent Cloud SecretId',
  'pages.setting.message.sms_provider.provider.tencent.secret_id.rule.0.message':
    'Tencent Cloud SecretId is required',
  'pages.setting.message.sms_provider.provider.tencent.secret_key.placeholder':
    'Enter the Tencent Cloud SecretKey',
  'pages.setting.message.sms_provider.provider.tencent.secret_key.rule.0.message':
    'Tencent Cloud SecretKey is required',
  'pages.setting.message.sms_provider.provider.tencent.sdk_app_id': 'SMS app ID',
  'pages.setting.message.sms_provider.provider.tencent.sdk_app_id.placeholder':
    'Enter the SMS app ID',
  'pages.setting.message.sms_provider.provider.tencent.sdk_app_id.rule.0.message':
    'Tencent Cloud SMS app ID is required',
  'pages.setting.message.sms_provider.provider.tencent.sign_name': 'SMS signature',
  'pages.setting.message.sms_provider.provider.tencent.sign_name.placeholder':
    'Enter the Tencent Cloud SMS signature',
  'pages.setting.message.sms_provider.provider.tencent.sign_name.rule.0.message':
    'Tencent Cloud SMS signature is required',
  'pages.setting.message.sms_provider.provider.qi_niu': 'Qiniu Cloud',
  'pages.setting.message.sms_provider.provider.qi_niu.access_key.placeholder':
    'Enter the Qiniu Cloud AccessKey',
  'pages.setting.message.sms_provider.provider.qi_niu.access_key.rule.0.message':
    'Qiniu Cloud AccessKey is required',
  'pages.setting.message.sms_provider.provider.qi_niu.secret_key.placeholder':
    'Enter the Qiniu Cloud SecretKey',
  'pages.setting.message.sms_provider.provider.qi_niu.secret_key.rule.0.message':
    'Qiniu Cloud SecretKey is required',
  'pages.setting.message.sms_provider.send_scene': 'Send scenarios',
  'pages.setting.message.sms_provider.send_scene.columns.name': 'Template type',
  'pages.setting.message.sms_provider.send_scene.columns.content': 'Template content',
  'pages.setting.message.sms_provider.send_scene.columns.code': 'Template ID/CODE',
  'pages.setting.message.sms_provider.send_scene.columns.center': 'Actions',
  'pages.setting.message.sms_provider.send_scene.columns.center.warning':
    'Configure the SMS ID/CODE first',
  'pages.setting.message.sms_provider.send_scene.modal.from': 'Send test SMS',
  'pages.setting.message.sms_provider.send_scene.modal.from.phone': 'Phone number',
  'pages.setting.message.sms_provider.send_scene.modal.from.name': 'Scenario',
  'pages.setting.message.sms_provider.send_scene.modal.from.content': 'Template content',
  'pages.setting.message.sms_provider.send_scene.modal.test.message':
    'Test SMS sent, check the phone for the verification code'
};
