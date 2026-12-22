export default {
  'pages.setting.security.desc':
    'Global security configuration such as password and session policies. Password policies define complexity, lockout/unlock strategies and whether history reuse is allowed; enabling the weak password dictionary checks password strength.',
  'pages.setting.basic_setting': 'Basic Settings',
  'pages.setting.security.basic.session_maximum': 'Concurrent Sessions',
  'pages.setting.security.basic.session_maximum.extra':
    'Maximum simultaneous sessions per user; -1 means unlimited.',
  'pages.setting.security.basic.session_valid_time': 'Session Validity',
  'pages.setting.security.basic.session_valid_time.addon_after': 'seconds',
  'pages.setting.security.basic.session_valid_time.extra':
    'The session expires after this period of inactivity. Range: 300-604800 seconds.',
  'pages.setting.security.basic.remember_me_validtime': 'Remember Me Validity',
  'pages.setting.security.basic.remember_me_validtime.addon_after': 'seconds',
  'pages.setting.security.basic.verify_code_valid_time': 'Verification Code Validity',
  'pages.setting.security.basic.verify_code_valid_time.extra':
    'Validity of verification codes during verification scenarios.',
  'pages.setting.security.basic.verify_code_valid_time.addon_after': 'minutes',
  'pages.setting.security.basic.login_failure_duration': 'Consecutive Failure Window',
  'pages.setting.security.basic.login_failure_duration.addon_after': 'minutes',
  'pages.setting.security.basic.login_failure.count': 'Consecutive Failure Count',
  'pages.setting.security.basic.login_failure_count.extra':
    'When consecutive login failures reach the configured count within the window, the account is locked.',
  'pages.setting.security.basic.login_failure_count.addon_after': 'auto lock',
  'pages.setting.security.basic.auto_unlock_time': 'Auto Unlock Time',
  'pages.setting.security.basic.auto_unlock_time.extra':
    'After a user is locked due to consecutive login failures, the account unlocks automatically when this time elapses.',
  'pages.setting.security.basic.auto_unlock_time.addon_after': 'minutes',
  'pages.setting.security.defense_policy': 'Defense Policy',
  'pages.setting.security.authentication_policy': 'Authentication Policy',
  'pages.setting.security.defense_policy.content_security_policy':
    'Content Security Policy',
  'pages.setting.security.defense_policy.brute_force_detection':
    'Brute Force Detection',
  'pages.setting.security.defense_policy.form.content_security_policy':
    'Content Security Policy',
  'pages.setting.security.defense_policy.form.content_security_policy.placeholder':
    'Please enter the content security policy',
  'pages.setting.security.defense_policy.form.content_security_policy.extra':
    'Content Security Policy (CSP) is an extra security layer that detects and mitigates certain attacks, including XSS and data injection.',
  'pages.setting.security.defense_policy.form.content_security_policy.required':
    'Content security policy is required'
};
