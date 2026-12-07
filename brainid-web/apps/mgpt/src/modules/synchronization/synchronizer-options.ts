export const SOURCE_TYPE_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'LDAP', labelKey: 'synchronizers.sourceTypes.ldap' },
  { value: 'MSAD', labelKey: 'synchronizers.sourceTypes.msad' },
  { value: 'JDBC', labelKey: 'synchronizers.sourceTypes.jdbc' },
  { value: 'FEISHU', labelKey: 'synchronizers.sourceTypes.feishu' },
  { value: 'DINGTALK', labelKey: 'synchronizers.sourceTypes.dingtalk' },
  { value: 'WORKWEIXIN', labelKey: 'synchronizers.sourceTypes.workweixin' }
];

export const SERVICE_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'ldapSynchronizerService', labelKey: 'synchronizers.services.ldap' },
  {
    value: 'activeDirectorySynchronizerService',
    labelKey: 'synchronizers.services.activeDirectory'
  },
  { value: 'jdbcSynchronizerService', labelKey: 'synchronizers.services.jdbc' },
  { value: 'feishuSynchronizerService', labelKey: 'synchronizers.services.feishu' },
  { value: 'dingtalkSynchronizerService', labelKey: 'synchronizers.services.dingtalk' },
  { value: 'workweixinSynchronizerService', labelKey: 'synchronizers.services.workweixin' }
];
