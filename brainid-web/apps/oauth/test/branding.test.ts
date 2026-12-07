import { describe, expect, it } from 'vitest';

import { loginBrandingPath, parseLoginBranding } from '../src/utils/branding';

const brandingData = {
  displayName: ' Portal ',
  logoUrl: 'https://cdn.example.com/logo.svg',
  backgroundColor: '#ffffff',
  primaryColor: '#1F6FEB',
  footerText: 'Powered by BrainID',
  customCss: '.login-card { border-radius: 1.5rem; }'
};

describe('login branding path', () => {
  it('points at the public branding endpoint and encodes the application id', () => {
    expect(loginBrandingPath('app-1')).toBe('/apis/brainid.tolim.cn/v1alpha1/sign/branding/app-1');
    expect(loginBrandingPath('app/1')).toBe(
      '/apis/brainid.tolim.cn/v1alpha1/sign/branding/app%2F1'
    );
  });
});

describe('parseLoginBranding', () => {
  it('keeps the whitelisted branding fields from the sign envelope', () => {
    expect(parseLoginBranding({ code: 0, data: brandingData })).toEqual({
      displayName: 'Portal',
      logoUrl: 'https://cdn.example.com/logo.svg',
      backgroundColor: '#ffffff',
      primaryColor: '#1F6FEB',
      footerText: 'Powered by BrainID',
      customCss: '.login-card { border-radius: 1.5rem; }'
    });
  });

  it('accepts image data urls for the logo', () => {
    const branding = parseLoginBranding({
      code: 0,
      data: { logoUrl: 'data:image/svg+xml;base64,PHN2Zy8+' }
    });

    expect(branding?.logoUrl).toBe('data:image/svg+xml;base64,PHN2Zy8+');
  });

  it('rejects insecure http logo urls', () => {
    expect(
      parseLoginBranding({
        code: 0,
        data: { logoUrl: 'http://cdn.example.com/logo.svg' }
      })
    ).toBeNull();
  });

  it('drops values that could escape the theme or inject scripts', () => {
    const branding = parseLoginBranding({
      code: 0,
      data: {
        primaryColor: 'red;background:url(https://evil.example.com)',
        backgroundColor: 'rgb(0 0 0)',
        logoUrl: 'javascript:alert(1)',
        customCss: '<script>alert(1)</script>'
      }
    });

    expect(branding).toBeNull();
  });

  it('rejects envelopes that do not report success', () => {
    expect(parseLoginBranding({ code: 2, data: brandingData })).toBeNull();
    expect(parseLoginBranding({ code: 0, data: null })).toBeNull();
    expect(parseLoginBranding(null)).toBeNull();
  });
});
