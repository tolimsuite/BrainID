export default {
  'pages.account.identity_source_detail.extra.delete': 'Delete Identity Source',
  'pages.account.identity_source_detail.extra.delete_confirm_title':
    'Delete this identity source?',
  'pages.account.identity_source_detail.extra.delete_confirm_content':
    'Deletion cannot be undone. Please proceed with caution!',
  'pages.account.identity_source_detail.common.action_type': 'Action',
  'pages.account.identity_source_detail.common.object_id': 'Object ID',
  'pages.account.identity_source_detail.common.object_name': 'Object Name',
  'pages.account.identity_source_detail.common.desc': 'Description',
  'pages.account.identity_source_detail.common.object_type': 'Object Type',
  'pages.account.identity_source_detail.common.app_secret': 'App Secret',
  'pages.account.identity_source_detail.common.callback_uri': 'Callback URL',
  'pages.account.identity_source_detail.common.app_secret.placeholder': 'Please enter the app secret',
  'pages.account.identity_source_detail.common.app_secret.rule.0.message': 'App secret is required',
  'pages.account.identity_source_detail.common.test_connect': 'Test Connection',
  'pages.account.identity_source_detail.common.test_succeed': 'Test succeeded',
  'pages.account.identity_source_detail.common.test_fail':
    'Connection test failed. Please verify the parameters.',
  'pages.account.identity_source_detail.warning.message': 'Identity source not found',
  'pages.account.identity_source_detail.name': 'Name',
  'pages.account.identity_source_detail.code': 'Code',
  'pages.account.identity_source_detail.remark': 'Remark',
  'pages.account.identity_source_detail.create_time': 'Create Time',
  'pages.account.identity_source_detail.page_container.tab_list.config': 'Sync Configuration',
  'pages.account.identity_source_detail.page_container.tab_list.sync_history': 'Sync History',
  'pages.account.identity_source_detail.page_container.tab_list.event_record': 'Event Records',
  'pages.account.identity_source_detail.step_form.base_config': 'Basic Configuration',
  'pages.account.identity_source_detail.step_form.strategy_config': 'Advanced Configuration',
  'pages.account.identity_source_detail.step_form.job_config': 'Job Configuration',
  'pages.account.identity_source_detail.sync_record.columns.status': 'Status',
  'pages.account.identity_source_detail.sync_record.drawer.title': 'Record Details',
  'pages.account.identity_source_detail.sync_history.title': 'Record Details',
  'pages.account.identity_source_detail.sync_history.columns.batch': 'Batch',
  'pages.account.identity_source_detail.sync_history.columns.trigger_type': 'Trigger Type',
  'pages.account.identity_source_detail.sync_history.columns.value_enum.value_enum.manual':
    'Manual',
  'pages.account.identity_source_detail.sync_history.columns.value_enum.value_enum.job': 'Job',
  'pages.account.identity_source_detail.sync_history.columns.object_type.value_enum.user': 'User',
  'pages.account.identity_source_detail.sync_history.columns.object_type.value_enum.organization':
    'Organization',
  'pages.account.identity_source_detail.sync_history.columns.created_count': 'Created',
  'pages.account.identity_source_detail.sync_history.columns.updated_count': 'Updated',
  'pages.account.identity_source_detail.sync_history.columns.deleted_count': 'Deleted',
  'pages.account.identity_source_detail.sync_history.columns.skipped_count': 'Skipped',
  'pages.account.identity_source_detail.sync_history.columns.start_time': 'Start Time',
  'pages.account.identity_source_detail.sync_history.columns.end_time': 'End Time',
  'pages.account.identity_source_detail.sync_history.columns.spend_time': 'Duration',
  'pages.account.identity_source_detail.sync_history.columns.status': 'Status',
  'pages.account.identity_source_detail.sync_history.columns.status.pending': 'Syncing',
  'pages.account.identity_source_detail.sync_history.columns.option': 'Actions',
  'pages.account.identity_source_detail.sync_history.tool_bar_render.title': 'Pull Now',
  'pages.account.identity_source_detail.sync_history.tool_bar_render.success.title':
    'Sync job triggered',
  'pages.account.identity_source_detail.sync_history.tool_bar_render.content.title':
    'BrainID will pull all departments and accounts within the identity source scope into the sync target organization.',
  'pages.account.identity_source_detail.sync_history.tool_bar_render.content.description':
    'BrainID will pull all departments and accounts within the identity source scope into the sync target organization.',
  'pages.account.identity_source_detail.strategy_config.target_extra.0':
    'The parent organization after identity source organizations are synced into BrainID.',
  'pages.account.identity_source_detail.strategy_config.target_extra.1':
    'If left blank, a top-level organization will be created automatically. This cannot be changed after configuration.',
  'pages.account.identity_source_detail.strategy_config.organization_policies':
    'Organization Policies',
  'pages.account.identity_source_detail.strategy_config.organization_policies.target_id':
    'Target Root Organization',
  'pages.account.identity_source_detail.strategy_config.organization_policies.target_id.placeholder':
    'Please select the target root organization',
  'pages.account.identity_source_detail.strategy_config.user_policies': 'User Policies',
  'pages.account.identity_source_detail.strategy_config.user_policies.default_password':
    'Default Password',
  'pages.account.identity_source_detail.strategy_config.user_policies.default_password.extra':
    'The default password set for accounts during sync. If not set, it is generated randomly according to the password policy.',
  'pages.account.identity_source_detail.strategy_config.user_policies.default_password.placeholder':
    'Please enter the default password',
  'pages.account.identity_source_detail.strategy_config.user_policies.enabled': 'Enabled',
  'pages.account.identity_source_detail.strategy_config.user_policies.enabled.extra.0':
    'Enabled by default. Whether users are enabled in BrainID when first synced.',
  'pages.account.identity_source_detail.strategy_config.user_policies.enabled.extra.1':
    'Note: when an identity source user is not enabled, the identity source takes precedence.',
  'pages.account.identity_source_detail.strategy_config.user_policies.email_notify':
    'Email Notification',
  'pages.account.identity_source_detail.strategy_config.user_policies.email_notify.extra':
    'Enabled by default. After a user is first synced successfully, an email is sent; if no email address is available, it cannot be sent.',
  'pages.account.identity_source_detail.job_config.alert.description':
    'The schedule must configure both weekdays and execution mode. Example: selecting Tuesday with "every 2 hours" means the sync runs every 2 hours on each Tuesday.',
  'pages.account.identity_source_detail.job_config.day_of_week.options.0': 'Every Day',
  'pages.account.identity_source_detail.job_config.day_of_week.rule.0.message':
    'This field is required',
  'pages.account.identity_source_detail.job_config.day_of_week.options.1': 'Monday',
  'pages.account.identity_source_detail.job_config.day_of_week.options.2': 'Tuesday',
  'pages.account.identity_source_detail.job_config.day_of_week.options.3': 'Wednesday',
  'pages.account.identity_source_detail.job_config.day_of_week.options.4': 'Thursday',
  'pages.account.identity_source_detail.job_config.day_of_week.options.5': 'Friday',
  'pages.account.identity_source_detail.job_config.day_of_week.options.6': 'Saturday',
  'pages.account.identity_source_detail.job_config.day_of_week.options.7': 'Sunday',
  'pages.account.identity_source_detail.job_config.mode.options.0': 'Periodic',
  'pages.account.identity_source_detail.job_config.mode.options.1': 'Scheduled',
  'pages.account.identity_source_detail.job_config.mode.rule.0.message':
    'Please configure the execution mode',
  'pages.account.identity_source_detail.job_config.interval.addon_before': 'Every',
  'pages.account.identity_source_detail.job_config.interval.addon_after': 'hours',
  'pages.account.identity_source_detail.job_config.interval.rule.0.message':
    'Please enter the interval in hours',
  'pages.account.identity_source_detail.job_config.time.addon_before': 'Execution Time',
  'pages.account.identity_source_detail.job_config.time.addon_before.rule.0.message':
    'Please select the execution time',
  'pages.account.identity_source_detail.event_record.columns.event_time': 'Event Time',
  'pages.account.identity_source_detail.event_record.columns.status': 'Event Status',
  'pages.account.identity_source_detail.basic_config.ding_talk.corp_id': 'Corp ID',
  'pages.account.identity_source_detail.basic_config.ding_talk.corp_id.placeholder':
    'Please enter the Corp ID',
  'pages.account.identity_source_detail.basic_config.ding_talk.corp_id.extra':
    'You can find the Corp ID in the top-right corner of the DingTalk Open Platform (https://open-dev.dingtalk.com/) home page.',
  'pages.account.identity_source_detail.basic_config.ding_talk.app_key': 'App Key',
  'pages.account.identity_source_detail.basic_config.ding_talk.app_key.placeholder':
    'Please enter the App Key',
  'pages.account.identity_source_detail.basic_config.ding_talk.app_key.extra':
    'You can find the AppKey on the Basic Information page of your app on the DingTalk Open Platform (https://open-dev.dingtalk.com/).',
  'pages.account.identity_source_detail.basic_config.ding_talk.app_key.rule.0.message':
    'App Key is required',
  'pages.account.identity_source_detail.basic_config.ding_talk.app_secret.extra':
    'You can find the AppSecret on the Basic Information page of your app on the DingTalk Open Platform (https://open-dev.dingtalk.com/).',
  'pages.account.identity_source_detail.basic_config.ding_talk.aes_key': 'AES Key',
  'pages.account.identity_source_detail.basic_config.ding_talk.aes_key.extra':
    'You can find the aes_key on the Events & Callbacks page of your app on the DingTalk Open Platform (https://open-dev.dingtalk.com/). Required for real-time sync.',
  'pages.account.identity_source_detail.basic_config.ding_talk.token': 'Signature Token',
  'pages.account.identity_source_detail.basic_config.ding_talk.token.extra':
    'You can find the token on the Events & Callbacks page of your app on the DingTalk Open Platform (https://open-dev.dingtalk.com/). Required for real-time sync.',
  'pages.account.identity_source_detail.basic_config.fei_shu.app_id': 'App ID',
  'pages.account.identity_source_detail.basic_config.fei_shu.app_id.placeholder':
    'Please enter the App ID',
  'pages.account.identity_source_detail.basic_config.fei_shu.app_id.extra':
    'Sign in to the Open Platform, click your app, and view the App ID on the Credentials & Basic Info page.',
  'pages.account.identity_source_detail.basic_config.fei_shu.app_id.rule.0.message':
    'App ID is required',
  'pages.account.identity_source_detail.basic_config.fei_shu.app_secret.extra':
    'Sign in to the Open Platform, click your app, and view the App Secret on the Credentials & Basic Info page.',
  'pages.account.identity_source_detail.basic_config.fei_shu.encrypt_key.extra':
    'The EncryptKey for Feishu event subscription, available on the Event Subscription page of your app on the Feishu Open Platform. Required for real-time sync.',
  'pages.account.identity_source_detail.basic_config.fei_shu.encrypt_key': 'Encrypt Key',
  'pages.account.identity_source_detail.basic_config.fei_shu.verification_token.extra':
    'The VerificationToken for Feishu event subscription, available on the Event Subscription page of your app on the Feishu Open Platform. Required for real-time sync.',
  'pages.account.identity_source_detail.basic_config.fei_shu.verification_token': 'Verification Token'
};
