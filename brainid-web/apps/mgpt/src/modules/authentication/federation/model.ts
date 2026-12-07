export const FEDERATION_TABS = ['oidc', 'saml', 'scim', 'identity-providers'] as const;

export const SCIM_RESOURCES = [
  { value: 'users', labelKey: 'federation.scim.resources.users' },
  { value: 'groups', labelKey: 'federation.scim.resources.groups' },
  { value: 'organizations', labelKey: 'federation.scim.resources.organizations' }
] as const;

export const DEFAULT_SAML_NAME_ID_FORMAT = 'urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified';
