export default {
  'pages.app.config.detail.error': 'No application selected',
  'pages.app.config.detail.extra.delete': 'Delete Application',
  'pages.app.config.detail.extra.delete_confirm_title': 'Delete this application?',
  'pages.app.config.detail.extra.delete_confirm_content':
    'Deletion cannot be undone. Please proceed with caution!',
  'pages.app.config.detail.config': 'Application Configuration',
  'pages.app.config.detail.config.id': 'Application ID',
  'pages.app.config.detail.config.code': 'Application Code',
  'pages.app.config.detail.config.name': 'Application Name',
  'pages.app.config.detail.config.name.rule.0.message': 'Application name is required',
  'pages.app.config.detail.config.icon': 'Application Icon',
  'pages.app.config.detail.config.icon.rule.0.message': 'Application icon is required',
  'pages.app.config.detail.config.icon.rule.1.message': 'Failed to upload the application icon',
  'pages.app.config.detail.config.icon.desc.1': 'Must be PNG/JPG format',
  'pages.app.config.detail.config.icon.desc.2': 'A 256 * 256 square icon is recommended',
  'pages.app.config.detail.config.enabled': 'Application Status',
  'pages.app.config.detail.config.type': 'Application Type',
  'pages.app.config.detail.config.group': 'Application Group',
  'pages.app.config.detail.config.require_auth_consent': 'Login authorization confirmation',
  'pages.app.config.detail.config.require_auth_consent.extra':
    'When enabled, users must first confirm the authorization on the application authorization page before they can sign in to the application.',
  'pages.app.config.detail.config.type.value_enum.custom_made': 'Custom Application',
  'pages.app.config.detail.config.type.value_enum.standard': 'Standard Application',
  'pages.app.config.detail.config.type.value_enum.self_developed': 'Self-developed Application',
  'pages.app.config.detail.config.protocol_name': 'Application Protocol',
  'pages.app.config.detail.config.client_id': 'Client ID',
  'pages.app.config.detail.config.client_secret': 'Client Secret',
  'pages.app.config.detail.config.create_time': 'Create Time',
  'pages.app.config.detail.config.remark': 'Remark',
  'pages.app.config.detail.config.logout_notification_url': 'Logout notification URL',
  'pages.app.config.detail.config.logout_notification_url.extra':
    'Required for every application. When the central session ends, BrainID POSTs a signed logout event to this URL and publishes it to RabbitMQ. HTTPS is required (HTTP is allowed for localhost).',
  'pages.app.config.detail.config.logout_notification_url.required':
    'A logout notification URL is required',
  'pages.app.config.detail.config.open_api_scopes': 'Open API Permissions',
  'pages.app.config.detail.config.open_api_scopes.extra':
    'Open API capabilities available to this application access token. All Open API access is denied when no permission is selected. directory, application, authn, identity_source, session, audit, statistics, setting, system, storage and integration grant full management access; account and user self-service endpoints only accept user OIDC access tokens.',
  'pages.app.config.detail.config.open_api_scopes.user_read': 'User read',
  'pages.app.config.detail.config.open_api_scopes.user_write': 'User write',
  'pages.app.config.detail.config.open_api_scopes.organization_read': 'Organization read',
  'pages.app.config.detail.config.open_api_scopes.organization_write': 'Organization write',
  'pages.app.config.detail.config.open_api_scopes.app_account_read': 'App account read',
  'pages.app.config.detail.config.open_api_scopes.app_account_write': 'App account write',
  'pages.app.config.detail.config.open_api_scopes.directory_read': 'Directory read (users, organizations, user groups)',
  'pages.app.config.detail.config.open_api_scopes.directory_write': 'Directory write (users, organizations, user groups)',
  'pages.app.config.detail.config.open_api_scopes.application_read': 'Application read',
  'pages.app.config.detail.config.open_api_scopes.application_write': 'Application write',
  'pages.app.config.detail.config.open_api_scopes.authn_read': 'Authentication configuration read',
  'pages.app.config.detail.config.open_api_scopes.authn_write': 'Authentication configuration write',
  'pages.app.config.detail.config.open_api_scopes.identity_source_read': 'Identity source read',
  'pages.app.config.detail.config.open_api_scopes.identity_source_write': 'Identity source write',
  'pages.app.config.detail.config.open_api_scopes.session_read': 'Session read',
  'pages.app.config.detail.config.open_api_scopes.session_write': 'Session write (including forced termination)',
  'pages.app.config.detail.config.open_api_scopes.audit_read': 'Audit log read',
  'pages.app.config.detail.config.open_api_scopes.statistics_read': 'Statistics read',
  'pages.app.config.detail.config.open_api_scopes.setting_read': 'Settings read',
  'pages.app.config.detail.config.open_api_scopes.setting_write': 'Settings write',
  'pages.app.config.detail.config.open_api_scopes.system_read': 'Administrator read',
  'pages.app.config.detail.config.open_api_scopes.system_write': 'Administrator write',
  'pages.app.config.detail.config.open_api_scopes.storage_read': 'Storage file read',
  'pages.app.config.detail.config.open_api_scopes.storage_write': 'Storage file read and upload',
  'pages.app.config.detail.config.open_api_scopes.account_read': 'User self-service read',
  'pages.app.config.detail.config.open_api_scopes.account_write': 'User self-service write',
  'pages.app.config.detail.config.open_api_scopes.integration_read': 'Integration read (webhooks, SCIM, export)',
  'pages.app.config.detail.config.open_api_scopes.integration_write': 'Integration write (webhooks, integration config)',
  'pages.app.config.detail.config.open_api_organization_ids': 'Open API Organization Scope',
  'pages.app.config.detail.config.open_api_organization_ids.extra':
    'Only constrains the original user, organization and app account Open API endpoints; full management scopes such as directory are not limited by this setting. Those original endpoints deny access when none is selected.',
  'pages.app.config.detail.config.open_api_organization_ids.placeholder':
    'Select organizations',
  'pages.app.config.detail.protocol_config': 'Protocol Configuration',
  'pages.app.config.detail.protocol_config.common.authorization_type': 'Authorization Scope',
  'pages.app.config.detail.protocol_config.common.authorization_type.extra':
    'If manual authorization is selected, permissions must be assigned in Access Authorization. If approval authorization is selected, users must submit an access request and are granted access automatically once an administrator approves it.',
  'pages.app.config.detail.protocol_config.common.authorization_type.rule.0.message':
    'Please select the authorization scope',
  'pages.app.config.detail.protocol_config.common.authorization_type.option.0':
    'Manual Authorization',
  'pages.app.config.detail.protocol_config.common.authorization_type.option.1':
    'All Members',
  'pages.app.config.detail.protocol_config.common.authorization_type.option.2':
    'Approval authorization',
  'pages.app.config.detail.protocol_config.form': 'Form Fill Single Sign-On',
  'pages.app.config.detail.protocol_config.form.login_url': 'Login Submit URL',
  'pages.app.config.detail.protocol_config.form.login_url.placeholder':
    'Please enter the login submit URL',
  'pages.app.config.detail.protocol_config.form.login_url.extra':
    'The full URL for form submission, starting with http:// or https://, e.g. https://oa.xxxx.com/login',
  'pages.app.config.detail.protocol_config.form.login_url.rule.0.message':
    'The application login URL is required',
  'pages.app.config.detail.protocol_config.form.login_url.rule.1.message': 'Invalid URL format',
  'pages.app.config.detail.protocol_config.form.username_field': 'Username Field Name',
  'pages.app.config.detail.protocol_config.form.username_field.placeholder':
    'Please enter the username field name',
  'pages.app.config.detail.protocol_config.form.username_field.extra':
    'The name attribute of the username input',
  'pages.app.config.detail.protocol_config.form.username_field.rule.0.message':
    'The username field name is required',
  'pages.app.config.detail.protocol_config.form.password_field': 'Password Field Name',
  'pages.app.config.detail.protocol_config.form.password_field.placeholder':
    'Please enter the password field name',
  'pages.app.config.detail.protocol_config.form.password_field.extra':
    'The name attribute of the password input',
  'pages.app.config.detail.protocol_config.form.password_field.rule.0.message':
    'The password field name is required',
  'pages.app.config.detail.protocol_config.form.password_encrypt_type.rule.0.message': 'Select a password encryption type',
  'pages.app.config.detail.protocol_config.form.password_encrypt_type':
    'Password Encryption Algorithm',
  'pages.app.config.detail.protocol_config.form.password_encrypt_type.extra':
    'The encryption algorithm type for the login password.',
  'pages.app.config.detail.protocol_config.form.password_encrypt_key':
    'Password Encryption Key',
  'pages.app.config.detail.protocol_config.form.password_encrypt_key.extra':
    'The encryption key for the login password.',
  'pages.app.config.detail.protocol_config.form.password_encrypt_key.rule.0.message':
    'The password encryption key is required',
  'pages.app.config.detail.protocol_config.form.username_encrypt_type':
    'Username Encryption Algorithm',
  'pages.app.config.detail.protocol_config.form.username_encrypt_type.extra':
    'The encryption algorithm type for the username.',
  'pages.app.config.detail.protocol_config.form.username_encrypt_key':
    'Username Encryption Key',
  'pages.app.config.detail.protocol_config.form.username_encrypt_key.extra':
    'The encryption key for the username.',
  'pages.app.config.detail.protocol_config.form.username_encrypt_key.rule.0.message':
    'The username encryption key is required',
  'pages.app.config.detail.protocol_config.form.submit_type': 'Login Submit Method',
  'pages.app.config.detail.protocol_config.form.submit_type.rule.0.message':
    'The login submit method is required',
  'pages.app.config.detail.protocol_config.form.other_field': 'Other Login Fields',
  'pages.app.config.detail.protocol_config.form.other_field.columns.field_name':
    'Attribute Name',
  'pages.app.config.detail.protocol_config.form.other_field.columns.field_name.rule.0':
    'This field is required',
  'pages.app.config.detail.protocol_config.form.other_field.columns.field_value':
    'Attribute Value',
  'pages.app.config.detail.protocol_config.form.other_field.columns.field_value.rule.0':
    'This field is required',
  'pages.app.config.detail.protocol_config.form.other_field.columns.option': 'Actions',
  'pages.app.config.detail.protocol_config.form.other_field.record_creator_props':
    'Add Other Field',
  'pages.app.config.detail.protocol_config.form.other_field.editable':
    'Delete this attribute?',
  'pages.app.config.detail.protocol_config.form.config_about': 'Configuration Info',
  'pages.app.config.detail.protocol_config.form.config_about.idp_sso_endpoint': 'SSO URL',
  'pages.app.config.detail.protocol_config.form.config_about.idp_sso_endpoint.extra':
    'The URL for applications to initiate single sign-on.',
  'pages.app.config.detail.protocol_config.jwt': 'JWT Single Sign-On',
  'pages.app.config.detail.protocol_config.jwt.redirect_url': 'SSO URL',
  'pages.app.config.detail.protocol_config.jwt.redirect_url.extra':
    'The JWT SSO URL of the business system. On single sign-on the system sends the id_token (parameter name id_token) to this URL; the business system obtains user info via the id_token and Public Key. If login is initiated from the business system (SP) with a redirect_uri parameter, the system validates it and redirects the browser with the id_token after success.',
  'pages.app.config.detail.protocol_config.jwt.redirect_url.rule.0.message':
    'Please enter the JWT SSO URL',
  'pages.app.config.detail.protocol_config.jwt.redirect_url.rule.1.message':
    'Invalid JWT SSO URL format',
  'pages.app.config.detail.protocol_config.jwt.target_link_url': 'Target Link URL',
  'pages.app.config.detail.protocol_config.jwt.target_link_url.extra':
    'The URL to redirect to after JWT SSO succeeds in the business system, usually a secondary page. When set, it is passed as target_link_url during SSO; otherwise a target_link_url request parameter is used if present. Optional.',
  'pages.app.config.detail.protocol_config.jwt.target_link_url.rule.0.message':
    'Invalid address format',
  'pages.app.config.detail.protocol_config.jwt.post_logout_redirect_uri': 'Post Logout Redirect URI',
  'pages.app.config.detail.protocol_config.jwt.post_logout_redirect_uri.extra':
    'The URL allowed for redirect after JWT single logout. It must match the post_logout_redirect_uri request parameter; when empty the target link url is used. Optional.',
  'pages.app.config.detail.protocol_config.jwt.post_logout_redirect_uri.rule.0.message':
    'Invalid address format',
  'pages.app.config.detail.protocol_config.jwt.binding_type': 'SSO Binding Type',
  'pages.app.config.detail.protocol_config.jwt.binding_type.extra':
    'The request method used to send the id_token to the JWT application.',
  'pages.app.config.detail.protocol_config.jwt.binding_type.rule.0.message':
    'The login submit method is required',
  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type':
    'id_token Subject Type',
  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.option.0': 'User ID',
  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.option.1':
    'Application Account',
  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.extra':
    'The subject (user) type of sub in the id_token',
  'pages.app.config.detail.protocol_config.jwt.idtoken_subject_type.rule.0.message':
    'Please select the subject type of sub in the id_token',
  'pages.app.config.detail.protocol_config.jwt.idtoken_time_to_live':
    'id_token Expiration',
  'pages.app.config.detail.protocol_config.jwt.idtoken_time_to_live.extra':
    'The validity period of the id_token in seconds. Range: 1-84600.',
  'pages.app.config.detail.protocol_config.jwt.idtoken_time_to_live.rule.0.message':
    'Please configure the id_token validity period',
  'pages.app.config.detail.protocol_config.jwt.config_about': 'Configuration Info',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_sso_endpoint': 'SSO URL',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_sso_endpoint.extra':
    'The URL for applications to initiate single sign-on.',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_slo_endpoint':
    'Logout Endpoint',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_slo_endpoint.extra':
    'The URL for applications to initiate single logout.',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert':
    'JWT Verification Public Key',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert.extra.0':
    'Download or copy the certificate and import or paste it into the application.',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert.extra.1':
    'Copy certificate content',
  'pages.app.config.detail.protocol_config.jwt.config_about.idp_encrypt_cert.extra.2':
    'Download .cer file',
  'pages.app.config.detail.protocol_config.oidc': 'OIDC Single Sign-On',
  'pages.app.config.detail.protocol_config.oidc.auth_grant_types': 'Grant Types',
  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.rule.0.message':
    'Please select the grant types',
  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.authorization_code.label.0':
    'Authorization Code',
  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.refresh_token.label.0':
    'Refresh Token',
  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.implicit.label.0':
    'Implicit',
  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.password.label.0':
    'Password',
  'pages.app.config.detail.protocol_config.oidc.auth_grant_types.option.device.label.0': 'Device',
  'pages.app.config.detail.protocol_config.oidc.basic_config': 'Basic Configuration',
  'pages.app.config.detail.protocol_config.oidc.authorization_code_params':
    'Authorization Code Mode Parameters',
  'pages.app.config.detail.protocol_config.oidc.implicit_warning':
    'The implicit grant type has security risks and is no longer recommended by the latest OAuth specification (V2.1). Use the authorization code mode with PKCE instead.',
  'pages.app.config.detail.protocol_config.oidc.password_warning':
    'The password grant type has security risks and is no longer recommended by the latest OAuth specification (V2.1). Use the authorization code mode with PKCE instead.',
  'pages.app.config.detail.protocol_config.oidc.require_proof_key': 'PKCE',
  'pages.app.config.detail.protocol_config.oidc.require_proof_key.extra':
    'PKCE (Proof Key for Code Exchange) is an OAuth 2.0 security extension that protects against CSRF, man-in-the-middle and other attacks.',
  'pages.app.config.detail.protocol_config.oidc.redirect_uris': 'Sign-in Redirect URI',
  'pages.app.config.detail.protocol_config.oidc.redirect_uris.extra':
    'Redirect URI whitelist. The redirect_uri carried by the application when requesting sign-in must be in the whitelist before the IAM redirects after authentication. Click Add to extend multiple entries.',
  'pages.app.config.detail.protocol_config.oidc.redirect_uris.rule.0.message':
    'Please configure the sign-in Redirect URI',
  'pages.app.config.detail.protocol_config.oidc.redirect_uris.rule.1.message':
    'Invalid Redirect URI format',
  'pages.app.config.detail.protocol_config.oidc.redirect_uris.placeholder':
    'Please enter the sign-in Redirect URI',
  'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris':
    'Logout Redirect URI',
  'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris.extra':
    'Logout Redirect URI whitelist. The post_logout_redirect_uri carried by the application must be in the whitelist before the IAM redirects. Click Add to extend multiple entries.',
  'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris.rule.0.message':
    'Please configure the logout Redirect URI',
  'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris.rule.1.message':
    'Invalid logout Redirect URI format',
  'pages.app.config.detail.protocol_config.oidc.post_logout_redirect_uris.placeholder':
    'Please enter the logout Redirect URI',
  'pages.app.config.detail.protocol_config.oidc.init_login_type': 'SSO Initiator',
  'pages.app.config.detail.protocol_config.oidc.init_login_type.rule.0.message':
    'Please configure the SSO initiator',
  'pages.app.config.detail.protocol_config.oidc.init_login_type.option.0':
    'Application only',
  'pages.app.config.detail.protocol_config.oidc.init_login_type.option.1':
    'User Center and application',
  'pages.app.config.detail.protocol_config.oidc.init_login_type.extra.0':
    'User Center: SSO is initiated by clicking in the User Center.',
  'pages.app.config.detail.protocol_config.oidc.init_login_type.extra.1':
    'Application: SSO is initiated by the application login.',
  'pages.app.config.detail.protocol_config.oidc.init_login_url': 'Login Initiation URL',
  'pages.app.config.detail.protocol_config.oidc.init_login_url.rule.0.message':
    'The login initiation URL must not be empty',
  'pages.app.config.detail.protocol_config.oidc.init_login_url.field_props':
    'Please enter the login link',
  'pages.app.config.detail.protocol_config.oidc.init_login_url.extra':
    'Clicking the application icon in the User Center navigates to this URL. Defaults to the BrainID sign-in page.',
  'pages.app.config.detail.protocol_config.oidc.advanced': 'Advanced Configuration',
  'pages.app.config.detail.protocol_config.oidc.grant_scopes': 'User Info Scopes',
  'pages.app.config.detail.protocol_config.oidc.grant_scopes.rule.0.message':
    'Please select the user info scopes',
  'pages.app.config.detail.protocol_config.oidc.grant_scopes.extra':
    'User information available after sign-in via the userinfo endpoint or by parsing the id_token.',
  'pages.app.config.detail.protocol_config.oidc.grant_scopes.option.1.label':
    'The application can obtain the signed-in user email.',
  'pages.app.config.detail.protocol_config.oidc.grant_scopes.option.2.label':
    'The application can obtain the signed-in user phone.',
  'pages.app.config.detail.protocol_config.oidc.grant_scopes.option.3.label':
    'The application can obtain the signed-in user profile.',
  'pages.app.config.detail.protocol_config.oidc.access_token_time_to_live':
    'access_token Expiration',
  'pages.app.config.detail.protocol_config.oidc.authorization_code_time_to_live':
    'authorization_code Expiration',
  'pages.app.config.detail.protocol_config.oidc.authorization_code_time_to_live.extra':
    'The authorization_code validity period of the authorization code mode.',
  'pages.app.config.detail.protocol_config.oidc.access_token_time_to_live.extra':
    'The access_token is used to call IAM APIs; after expiry, refresh it with the refresh_token or sign in again.',
  'pages.app.config.detail.protocol_config.oidc.refresh_token_time_to_live':
    'refresh_token Expiration',
  'pages.app.config.detail.protocol_config.oidc.refresh_token_time_to_live.extra':
    'Used to obtain new access_token and id_token; after expiry the user must sign in again.',
  'pages.app.config.detail.protocol_config.oidc.id_token_time_to_live':
    'id_token Expiration',
  'pages.app.config.detail.protocol_config.oidc.reuse_refresh_token':
    'Reuse Refresh Token',
  'pages.app.config.detail.protocol_config.oidc.reuse_refresh_token.extra':
    'Whether to reuse the old refresh token or issue a new one when refreshing the access token.',
  'pages.app.config.detail.protocol_config.oidc.id_token_time_to_live.extra':
    'The id_token identifies the user in JWT format and allows applications to verify identity with the public key. Minimum 5 minutes, maximum 24 hours; after expiry refresh with the refresh_token or sign in again.',
  'pages.app.config.detail.protocol_config.oidc.id_token_signature_algorithm':
    'id_token Signature Algorithm',
  'pages.app.config.detail.protocol_config.oidc.id_token_signature_algorithm.extra':
    'The asymmetric algorithm used to sign the id_token.',
  'pages.app.config.detail.protocol_config.oidc.id_token_signature_algorithm.rule.0.message':
    'Please configure the id_token signature algorithm',
  'pages.app.config.detail.protocol_config.oidc.config_about': 'Configuration Info',
  'pages.app.config.detail.protocol_config.oidc.config_about.issuer.extra':
    'The field identifying the token issuer; also the baseUrl of the endpoints below.',
  'pages.app.config.detail.protocol_config.oidc.discovery_endpoint': 'Discovery Endpoint',
  'pages.app.config.detail.protocol_config.oidc.discovery_endpoint.extra':
    'Publicly accessible for obtaining supported endpoints, modes and parameters of the IAM.',
  'pages.app.config.detail.protocol_config.oidc.authorization_endpoint':
    'Authorization Endpoint',
  'pages.app.config.detail.protocol_config.oidc.authorization_endpoint.extra':
    'The URL for applications to initiate single sign-on.',
  'pages.app.config.detail.protocol_config.oidc.token_endpoint': 'Token Endpoint',
  'pages.app.config.detail.protocol_config.oidc.token_endpoint.extra':
    'The backend endpoint applications call with the code to exchange for tokens during SSO.',
  'pages.app.config.detail.protocol_config.oidc.revoke_endpoint': 'Token Revocation Endpoint',
  'pages.app.config.detail.protocol_config.oidc.jwks_endpoint': 'JWKS Endpoint',
  'pages.app.config.detail.protocol_config.oidc.jwks_endpoint.extra':
    'The public key endpoint used to verify the id_token and complete SSO. Public keys may rotate.',
  'pages.app.config.detail.protocol_config.oidc.userinfo_endpoint': 'Userinfo Endpoint',
  'pages.app.config.detail.protocol_config.oidc.userinfo_endpoint.extra':
    'After sign-in, call this endpoint with the access_token to obtain basic account information.',
  'pages.app.config.detail.protocol_config.oidc.end_session_endpoint':
    'End Session Endpoint',
  'pages.app.config.detail.protocol_config.oidc.end_session_endpoint.extra':
    'The end session endpoint can trigger single logout.',
  'pages.app.config.detail.protocol_config.app_account': 'Application Accounts',
  'pages.app.config.detail.protocol_config.app_account.columns.username':
    'System User',
  'pages.app.config.detail.protocol_config.app_account.columns.account':
    'Application Account',
  'pages.app.config.detail.protocol_config.app_account.columns.is_default':
    'Default Account',
  'pages.app.config.detail.protocol_config.app_account.columns.create_time': 'Added Time',
  'pages.app.config.detail.protocol_config.app_account.columns.option': 'Actions',
  'pages.app.config.detail.protocol_config.app_account.columns.remove_title':
    'Delete this application account?',
  'pages.app.config.detail.protocol_config.app_account.columns.remove_content':
    'Deletion cannot be undone. Please proceed with caution!',
  'pages.app.config.detail.protocol_config.app_account.columns.option.default.confirm.content':
    'Set this application account as default?',
  'pages.app.config.detail.protocol_config.app_account.create_app_account':
    'Add Application Account',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.user_id.rule.0.message':
    'Please select a system user',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.user_id.placeholder':
    'Search users by username, phone or email',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.account':
    'Application Username',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.account.rule.0.message':
    'Please enter the username used to access the application',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.password':
    'Application Password',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.password.rule.0.message':
    'Please enter the password used to access the application',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.app_identity':
    'Application Identity',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.app_identity.rule.0.message':
    'Please enter the identity used to access the application',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.is_default':
    'Is Default',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.is_default.rule.0.message':
    'Please select whether it is default',
  'pages.app.config.detail.protocol_config.app_account.create_app_account.modal_form.is_default.check':
    'A user can only have one default application account',
  'pages.app.config.detail.protocol_config.access_policy': 'Access Authorization',
  'pages.app.config.detail.protocol_config.access_policy.columns.subject_name':
    'Authorized Subject',
  'pages.app.config.detail.protocol_config.access_policy.columns.subject_type':
    'Subject Type',
  'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.user':
    'User',
  'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.user_group':
    'User Group',
  'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.organization':
    'Organization',
  'pages.app.config.detail.protocol_config.access_policy.columns.subject_type.value_enum.position':
    'Position',
  'pages.app.config.detail.protocol_config.access_policy.columns.enabled': 'Status',
  'pages.app.config.detail.protocol_config.access_policy.columns.enabled.false': 'Disabled',
  'pages.app.config.detail.protocol_config.access_policy.columns.enabled.true': 'Enabled',
  'pages.app.config.detail.protocol_config.access_policy.columns.disable_title':
    'Disable this subject authorization?',
  'pages.app.config.detail.protocol_config.access_policy.columns.disable_content':
    'The subject authorization will be invalid after disabling.',
  'pages.app.config.detail.protocol_config.access_policy.columns.enable_title':
    'Enable this subject authorization?',
  'pages.app.config.detail.protocol_config.access_policy.columns.enable_content':
    'The subject authorization will take effect after enabling.',
  'pages.app.config.detail.protocol_config.access_policy.columns.create_time':
    'Authorized Time',
  'pages.app.config.detail.protocol_config.access_policy.columns.option': 'Actions',
  'pages.app.config.detail.protocol_config.access_policy.columns.remove_title':
    'Cancel this subject authorization?',
  'pages.app.config.detail.protocol_config.access_policy.columns.remove_content':
    'Cancelled authorizations cannot be restored automatically.',
  'pages.app.config.detail.protocol_config.access_policy.create_policy':
    'Add Authorization',
  'pages.app.config.detail.protocol_config.access_policy.cancel_policy':
    'Cancel Authorization',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type':
    'Authorization Type',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.rule.0.message':
    'Please select the authorization type',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user':
    'Authorized Users',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user.rule.0.message':
    'Please select authorized users',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user.placeholder':
    'Search users by username',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user_group':
    'Authorized Groups',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_user_group.rule.0.message':
    'Please select authorized groups',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_organization':
    'Authorized Organizations',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_organization.rule.0.message':
    'Please select organization nodes',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_position':
    'Authorized Positions',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_position.rule.0.message':
    'Please select authorized positions',
  'pages.app.config.detail.protocol_config.access_policy.create_policy.modal_form.subject_type.auth_position.placeholder':
    'Select positions',
  'pages.app.config.detail.protocol_config.cas': 'CAS Single Sign-On',
  'pages.app.config.detail.protocol_config.cas.basic_config': 'Basic Configuration',
  'pages.app.config.detail.protocol_config.cas.service_urls': 'Allowed Service URLs',
  'pages.app.config.detail.protocol_config.cas.service_urls.placeholder': 'https://app.example.com/cas',
  'pages.app.config.detail.protocol_config.cas.service_urls.extra': 'The service parameter of CAS login and ticket validation must exactly match one of these URLs.',
  'pages.app.config.detail.protocol_config.cas.service_urls.rule.0.message': 'Please enter a service URL',
  'pages.app.config.detail.protocol_config.cas.service_urls.rule.1.message': 'Invalid URL format',
  'pages.app.config.detail.protocol_config.cas.ticket_ttl': 'Service Ticket TTL',
  'pages.app.config.detail.protocol_config.cas.ticket_ttl.extra': 'Validity period of a CAS service ticket in seconds. Range: 10-600.',
  'pages.app.config.detail.protocol_config.cas.ticket_ttl.rule.0.message': 'Please configure the service ticket TTL',
  'pages.app.config.detail.protocol_config.cas.pgt_ttl': 'Proxy Granting Ticket TTL',
  'pages.app.config.detail.protocol_config.cas.pgt_ttl.extra': 'Validity period of a CAS proxy granting ticket in seconds. Range: 60-2592000.',
  'pages.app.config.detail.protocol_config.cas.pgt_ttl.rule.0.message': 'Please configure the PGT TTL',
  'pages.app.config.detail.protocol_config.cas.init_login_url': 'Login Initiation URL',
  'pages.app.config.detail.protocol_config.cas.init_login_url.field_props': 'Please enter the login link',
  'pages.app.config.detail.protocol_config.cas.init_login_url.extra': 'URL opened when launching the application from the User Center. Optional.',
  'pages.app.config.detail.protocol_config.cas.config_about': 'Configuration Info',
  'pages.app.config.detail.protocol_config.cas.login_endpoint': 'CAS Login Endpoint',
  'pages.app.config.detail.protocol_config.cas.logout_endpoint': 'CAS Logout Endpoint',
  'pages.app.config.detail.protocol_config.cas.service_validate_endpoint': 'CAS 2.0 serviceValidate Endpoint',
  'pages.app.config.detail.protocol_config.cas.p3_service_validate_endpoint': 'CAS 3.0 p3/serviceValidate Endpoint',
  'pages.app.config.detail.protocol_config.cas.validate_endpoint': 'CAS 1.0 validate Endpoint',
  'pages.app.config.detail.protocol_config.cas.proxy_endpoint': 'CAS 2.0 proxy Endpoint',
  'pages.app.config.detail.protocol_config.cas.proxy_validate_endpoint': 'CAS 2.0 proxyValidate Endpoint',
  'pages.app.config.detail.protocol_config.cas.p3_proxy_validate_endpoint': 'CAS 3.0 p3/proxyValidate Endpoint',
  'pages.app.config.detail.protocol_config.saml': 'SAML 2.0 Single Sign-On',
  'pages.app.config.detail.protocol_config.saml.basic_config': 'Basic Configuration',
  'pages.app.config.detail.protocol_config.saml.sp_entity_id': 'SP Entity ID',
  'pages.app.config.detail.protocol_config.saml.sp_entity_id.extra': 'The EntityID declared by the service provider. Incoming AuthnRequests must come from this entity.',
  'pages.app.config.detail.protocol_config.saml.sp_entity_id.rule.0.message': 'Please enter the SP entity ID',
  'pages.app.config.detail.protocol_config.saml.acs_url': 'Assertion Consumer Service URL',
  'pages.app.config.detail.protocol_config.saml.acs_url.extra': 'The endpoint where the service provider receives the SAML Response.',
  'pages.app.config.detail.protocol_config.saml.acs_url.rule.0.message': 'Please enter the assertion consumer service URL',
  'pages.app.config.detail.protocol_config.saml.acs_url.rule.1.message': 'Invalid URL format',
  'pages.app.config.detail.protocol_config.saml.name_id_format': 'NameID Format',
  'pages.app.config.detail.protocol_config.saml.name_id_format.rule.0.message': 'Please select the NameID format',
  'pages.app.config.detail.protocol_config.saml.name_id_value_type': 'NameID Value',
  'pages.app.config.detail.protocol_config.saml.name_id_value_type.option.username': 'Username',
  'pages.app.config.detail.protocol_config.saml.name_id_value_type.option.email': 'Email',
  'pages.app.config.detail.protocol_config.saml.name_id_value_type.option.user_id': 'User ID',
  'pages.app.config.detail.protocol_config.saml.name_id_value_type.rule.0.message': 'Please select the NameID value',
  'pages.app.config.detail.protocol_config.saml.assertion_ttl': 'Assertion TTL',
  'pages.app.config.detail.protocol_config.saml.assertion_ttl.extra': 'Validity period of the assertion in seconds. Range: 60-3600.',
  'pages.app.config.detail.protocol_config.saml.assertion_ttl.rule.0.message': 'Please configure the assertion TTL',
  'pages.app.config.detail.protocol_config.saml.sign_assertion': 'Sign Assertion',
  'pages.app.config.detail.protocol_config.saml.sign_assertion.extra': 'When enabled the assertion is signed; otherwise the SAML response is signed.',
  'pages.app.config.detail.protocol_config.saml.slo_url': 'Single Logout URL',
  'pages.app.config.detail.protocol_config.saml.slo_url.extra': 'The service provider SingleLogoutService endpoint used to send LogoutRequest and LogoutResponse messages.',
  'pages.app.config.detail.protocol_config.saml.slo_url.rule.0.message': 'Invalid URL format',
  'pages.app.config.detail.protocol_config.saml.require_signed_requests': 'Require Signed Requests',
  'pages.app.config.detail.protocol_config.saml.require_signed_requests.extra': 'Rejects unsigned AuthnRequests. LogoutRequests are always required to be signed.',
  'pages.app.config.detail.protocol_config.saml.sp_signing_certificate': 'SP Signing Certificate',
  'pages.app.config.detail.protocol_config.saml.sp_signing_certificate.extra': 'PEM encoded certificate used to verify AuthnRequest and LogoutRequest signatures from the SP.',
  'pages.app.config.detail.protocol_config.saml.encrypt_assertion': 'Encrypt Assertion',
  'pages.app.config.detail.protocol_config.saml.encrypt_assertion.extra': 'Encrypts the SAML assertion with the service provider encryption certificate.',
  'pages.app.config.detail.protocol_config.saml.sp_encryption_certificate': 'SP Encryption Certificate',
  'pages.app.config.detail.protocol_config.saml.sp_encryption_certificate.extra': 'PEM encoded certificate used to encrypt SAML assertions for the SP.',
  'pages.app.config.detail.protocol_config.saml.init_login_url': 'Login Initiation URL',
  'pages.app.config.detail.protocol_config.saml.init_login_url.field_props': 'Please enter the login link',
  'pages.app.config.detail.protocol_config.saml.init_login_url.extra': 'URL opened when launching the application from the User Center. Optional.',
  'pages.app.config.detail.protocol_config.saml.config_about': 'Configuration Info',
  'pages.app.config.detail.protocol_config.saml.entity_id': 'IdP Entity ID',
  'pages.app.config.detail.protocol_config.saml.metadata_endpoint': 'IdP Metadata Endpoint',
  'pages.app.config.detail.protocol_config.saml.sso_endpoint': 'IdP SSO Endpoint',
  'pages.app.config.detail.protocol_config.saml.slo_endpoint': 'IdP Single Logout Endpoint',
};
