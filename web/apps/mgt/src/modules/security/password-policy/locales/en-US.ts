export default {
  'pages.setting.security.password_policy': 'Password Policy',
  'pages.setting.security.password_policy.rule.0.message':
    'Configure password-related policies. Once saved, all password creation or changes are validated.',
  'pages.setting.security.password_policy.password_length_limit': 'Password Length',
  'pages.setting.security.password_policy.password_least_length': 'Minimum Length',
  'pages.setting.security.password_policy.password_biggest_length': 'Maximum Length',
  'pages.setting.security.password_policy.password_length_range_invalid':
    'Minimum length cannot exceed maximum length',
  'pages.setting.security.password_policy.password_complexity': 'Password Complexity',
  'pages.setting.security.password_policy.0': 'Any password',
  'pages.setting.security.password_policy.1': 'Must contain digits and letters',
  'pages.setting.security.password_policy.2': 'Must contain digits and uppercase letters',
  'pages.setting.security.password_policy.3':
    'Must contain digits, uppercase letters, lowercase letters and special characters',
  'pages.setting.security.password_policy.4':
    'Must contain at least two of digits, letters and special characters',
  'pages.setting.security.password_policy.5':
    'Must contain at least three of digits, uppercase letters, lowercase letters and special characters',
  'pages.setting.security.password_policy.password_expiration_check':
    'Password Expiration',
  'pages.setting.security.password_policy.password_expiration_check.tooltip':
    'When enabled, the system tracks the password set time',
  'pages.setting.security.password_policy.password_expiration_check.expiration-date':
    'Validity',
  'pages.setting.security.password_policy.password_expiration_check.day': 'days',
  'pages.setting.security.password_policy.before_expiration': 'Warn Before Expiry',
  'pages.setting.security.password_policy.before_expiration.day': 'days in advance',
  'pages.setting.security.password_policy.password_same_characters':
    'Repeated Characters',
  'pages.setting.security.password_policy.password_same_characters.tooltip':
    'The maximum number of consecutive identical characters allowed in a password',
  'pages.setting.security.password_policy.user_info_check': 'User Info Check',
  'pages.setting.security.password_policy.user_info_check.tooltip':
    'When enabled, the password cannot contain the username, phone, email prefix or name pinyin',
  'pages.setting.security.password_policy.hist_password_check': 'History Check',
  'pages.setting.security.password_policy.hist_password_check.tooltip':
    'Check whether the new password matches history passwords.',
  'pages.setting.security.password_policy.range_password_history':
    'History Password Range',
  'pages.setting.security.password_policy.range_password_history.tooltip':
    'Check the history password range; the value must be between 1 and 10.',
  'pages.setting.security.password_policy.illegal-character-sequences':
    'Illegal Character Sequences',
  'pages.setting.security.password_policy.illegal_character_sequences.tooltip':
    'Prevent illegal character sequences such as keyboard, letter and digit sequences.',
  'pages.setting.security.password_policy.weak_password_checking':
    'Weak Password Check',
  'pages.setting.security.password_policy.weak_password_checking.tooltip':
    'Weak passwords are easily guessed or cracked. When setting or changing a password that appears in the weak password dictionary, the system forces the user to reset it.',
  'pages.setting.security.password_policy.weak_password_checking.password_library':
    'Built-in Weak Password Library',
  'pages.setting.security.password_policy.other_weak_passwords':
    'Other Weak Passwords',
  'pages.setting.security.password_policy.other_weak_passwords.extra':
    'One weak password per line',
  'pages.setting.security.password_policy.tabs.global': 'Global default policy',
  'pages.setting.security.password_policy.tabs.fine_grained': 'Fine-grained policies',
  'pages.setting.security.password_policy.fine_grained.create': 'Create policy',
  'pages.setting.security.password_policy.fine_grained.search.name.placeholder':
    'Search by policy name',
  'pages.setting.security.password_policy.fine_grained.columns.name': 'Policy name',
  'pages.setting.security.password_policy.fine_grained.columns.description': 'Description',
  'pages.setting.security.password_policy.fine_grained.columns.priority': 'Priority',
  'pages.setting.security.password_policy.fine_grained.columns.user_scope': 'User scope',
  'pages.setting.security.password_policy.fine_grained.columns.user_scope.all_users':
    'All users',
  'pages.setting.security.password_policy.fine_grained.columns.user_scope.custom':
    '{count} condition(s)',
  'pages.setting.security.password_policy.fine_grained.columns.enabled': 'Status',
  'pages.setting.security.password_policy.fine_grained.columns.enabled.yes': 'Enabled',
  'pages.setting.security.password_policy.fine_grained.columns.enabled.no': 'Disabled',
  'pages.setting.security.password_policy.fine_grained.columns.update_time': 'Updated',
  'pages.setting.security.password_policy.fine_grained.columns.actions': 'Actions',
  'pages.setting.security.password_policy.fine_grained.actions.edit': 'Edit',
  'pages.setting.security.password_policy.fine_grained.actions.enable': 'Enable',
  'pages.setting.security.password_policy.fine_grained.actions.disable': 'Disable',
  'pages.setting.security.password_policy.fine_grained.actions.delete': 'Delete',
  'pages.setting.security.password_policy.fine_grained.actions.move_up': 'Move up',
  'pages.setting.security.password_policy.fine_grained.actions.move_down': 'Move down',
  'pages.setting.security.password_policy.fine_grained.actions.delete_title':
    'Delete password policy',
  'pages.setting.security.password_policy.fine_grained.actions.delete_confirm':
    'Delete policy "{name}"? This action cannot be undone.',
  'pages.setting.security.password_policy.fine_grained.actions.delete_success':
    'Policy deleted',
  'pages.setting.security.password_policy.fine_grained.actions.status_success':
    'Policy status updated',
  'pages.setting.security.password_policy.fine_grained.actions.sort_success':
    'Policy order updated',
  'pages.setting.security.password_policy.fine_grained.actions.save_failed':
    'Operation failed',
  'pages.setting.security.password_policy.form.title.create': 'Create password policy',
  'pages.setting.security.password_policy.form.title.edit': 'Edit password policy',
  'pages.setting.security.password_policy.form.back': 'Back to policies',
  'pages.setting.security.password_policy.form.name': 'Policy name',
  'pages.setting.security.password_policy.form.name.placeholder': 'Enter a policy name',
  'pages.setting.security.password_policy.form.name.required': 'Enter a policy name',
  'pages.setting.security.password_policy.form.name.too_long':
    'Policy name must not exceed 128 characters',
  'pages.setting.security.password_policy.form.description': 'Description',
  'pages.setting.security.password_policy.form.description.placeholder':
    'Optional description of the policy',
  'pages.setting.security.password_policy.form.priority': 'Priority',
  'pages.setting.security.password_policy.form.priority.tooltip':
    'Lower values are evaluated first.',
  'pages.setting.security.password_policy.form.priority.required': 'Enter a priority',
  'pages.setting.security.password_policy.form.user_scope': 'User scope',
  'pages.setting.security.password_policy.form.user_scope.required':
    'Select a user scope',
  'pages.setting.security.password_policy.form.user_scope.help':
    'With "All users", the policy applies to every user except excluded users. With "Custom", it applies to users matching any condition.',
  'pages.setting.security.password_policy.form.user_scope.all_users': 'All users',
  'pages.setting.security.password_policy.form.user_scope.custom': 'Custom',
  'pages.setting.security.password_policy.form.subject_type': 'Condition type',
  'pages.setting.security.password_policy.form.subject_type.required':
    'Select a condition type',
  'pages.setting.security.password_policy.form.subject_type.user': 'User',
  'pages.setting.security.password_policy.form.subject_type.user_group': 'User group',
  'pages.setting.security.password_policy.form.subject_type.organization':
    'Organization',
  'pages.setting.security.password_policy.form.subject_type.position': 'Position',
  'pages.setting.security.password_policy.form.subject_ids.placeholder': 'Select users',
  'pages.setting.security.password_policy.form.subject_ids.user_group.placeholder':
    'Select user groups',
  'pages.setting.security.password_policy.form.subject_ids.organization.placeholder':
    'Select organizations',
  'pages.setting.security.password_policy.form.subject_ids.position.placeholder':
    'Select positions',
  'pages.setting.security.password_policy.form.subject_ids.required':
    'Select at least one target',
  'pages.setting.security.password_policy.form.add_subject':
    'Add user scope condition',
  'pages.setting.security.password_policy.form.remove_subject': 'Remove condition',
  'pages.setting.security.password_policy.form.custom_scope.required':
    'At least one condition is required for a custom user scope',
  'pages.setting.security.password_policy.form.excluded_users': 'Excluded users',
  'pages.setting.security.password_policy.form.excluded_users.placeholder':
    'Search users by username',
  'pages.setting.security.password_policy.form.excluded_users.help':
    'Excluded users are not subject to this policy.',
  'pages.setting.security.password_policy.form.cancel': 'Cancel',
  'pages.setting.security.password_policy.form.submit': 'Save policy',
  'pages.setting.security.password_policy.form.save_success': 'Password policy saved',
  'pages.setting.security.password_policy.form.save_failed':
    'Failed to save the password policy'
};
