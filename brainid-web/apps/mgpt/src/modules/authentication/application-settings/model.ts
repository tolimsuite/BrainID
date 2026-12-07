import type { ApplicationBrandingValues, OAuthClientKeyValues } from '../../../services/app-admin';

export const APP_ADMIN_TABS = [
  'protocols',
  'keys',
  'branding',
  'extend',
  'actions',
  'adapters'
] as const;

export type BrandingForm = Required<
  Pick<
    ApplicationBrandingValues,
    'displayName' | 'logoUrl' | 'backgroundColor' | 'primaryColor' | 'footerText' | 'customCss'
  >
>;

export function emptyBrandingForm(): BrandingForm {
  return {
    displayName: '',
    logoUrl: '',
    backgroundColor: '',
    primaryColor: '',
    footerText: '',
    customCss: ''
  };
}

export const BRANDING_FIELDS = [
  ['displayName', 'appAdmin.branding.displayName'],
  ['logoUrl', 'appAdmin.branding.logoUrl'],
  ['backgroundColor', 'appAdmin.branding.backgroundColor'],
  ['primaryColor', 'appAdmin.branding.primaryColor'],
  ['footerText', 'appAdmin.branding.footerText']
] as const;

export type ClientKeyForm = Required<OAuthClientKeyValues>;

export function emptyClientKeyForm(): ClientKeyForm {
  return { kid: '', alg: 'RS256', publicKey: '' };
}
